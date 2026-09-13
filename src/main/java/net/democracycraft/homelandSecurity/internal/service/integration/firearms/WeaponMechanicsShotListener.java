package net.democracycraft.homelandSecurity.internal.service.integration.firearms;

import me.deecaad.weaponmechanics.weapon.damage.ProjectileDamageSource;
import me.deecaad.weaponmechanics.weapon.damage.WeaponDamageSource;
import me.deecaad.weaponmechanics.weapon.damage.WeaponDamageType;
import me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.WeaponProjectile;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileEndEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitBlockEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitEntityEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponDamageEntityEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightParticipants;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.PendingWeaponHits;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.WeaponHit;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotDetails;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotSegment;
import net.democracycraft.homelandSecurity.internal.util.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Listens to WeaponMechanics and translates what it says into what the fight recorder understands.
 * <p>
 * The only class allowed to import {@code me.deecaad}. Every handler in it copies numbers and
 * enqueues; none of them looks up an entity beyond the one the event hands it, serialises an item
 * more than once a second per shooter, or touches fight state. That is what keeps a shootout off
 * the main thread, and it is the rule to hold any future handler to.
 * <ul>
 *   <li>A shot is remembered by its projectile: launch point, angles, weapon bytes.</li>
 *   <li>A hit stores a {@link WeaponHit} for the damage event WeaponMechanics fires next, so the
 *       one recording path builds the attack with the right item, distance and direction.</li>
 *   <li>A projectile that ends without hitting anybody becomes a {@link ShotSegment} for the
 *       intent worker, which decides off the main thread who it was aimed at.</li>
 * </ul>
 * Recording from these events directly would write two attacks per bullet. Do not.
 */
public final class WeaponMechanicsShotListener implements Listener {

    /** How long one serialisation of a shooter's weapon is reused. The ammo count in the item changes every shot; a display copy a few rounds off does not matter. */
    private static final long WEAPON_BYTES_TTL_TICKS = 20L;

    private final PendingWeaponHits hits;
    private final ShotIntentPipeline pipeline;
    private final LongSupplier currentTick;

    /** Weak keys: a projectile has no id, dies on its own, and WeaponMechanics keeps the only strong reference. */
    private final Map<WeaponProjectile, ShotOrigin> origins = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<UUID, CachedWeapon> weaponBytesByShooter = new ConcurrentHashMap<>();

    public WeaponMechanicsShotListener(@NotNull PendingWeaponHits hits, @NotNull ShotIntentPipeline pipeline,
                                       @NotNull LongSupplier currentTick) {
        this.hits = hits;
        this.pipeline = pipeline;
        this.currentTick = currentTick;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(@NotNull WeaponShootEvent event) {
        WeaponProjectile projectile = event.getProjectile();
        LivingEntity shooter = projectile.getShooter();
        if (!(shooter instanceof Player) || !FightParticipants.isValid(shooter)) return;
        World world = projectile.getWorld();
        if (world == null) return;

        Vector launch = projectile.getLocation();
        Location eyes = shooter.getEyeLocation();
        long tick = currentTick.getAsLong();
        byte[] weaponBytes = weaponBytes(shooter.getUniqueId(), projectile.getWeaponTitle(), projectile.getWeaponStack(), tick);
        origins.put(projectile, new ShotOrigin(shooter.getUniqueId(), world.getUID(),
                launch.getX(), launch.getY(), launch.getZ(), eyes.getYaw(), eyes.getPitch(), weaponBytes));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitEntity(@NotNull ProjectileHitEntityEvent event) {
        ShotOrigin origin = origins.get(event.getProjectile());
        if (origin != null) origin.hitSomebody = true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitBlock(@NotNull ProjectileHitBlockEvent event) {
        ShotOrigin origin = origins.get(event.getProjectile());
        if (origin != null) origin.lastBlockHit = event.getHitLocation();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(@NotNull WeaponDamageEntityEvent event) {
        LivingEntity shooter = event.getShooter();
        LivingEntity victim = event.getVictim();
        // A shot fired through the API can have no shooter; nothing to attribute it to.
        if (shooter == null || victim == null || !FightParticipants.isValid(shooter) || !FightParticipants.isValid(victim)) return;

        WeaponDamageSource source = event.getSource();
        boolean projectile = source.getDamageType() != WeaponDamageType.MELEE;
        ShotOrigin origin = source instanceof ProjectileDamageSource fromProjectile
                ? origins.get(fromProjectile.getProjectile())
                : null;
        long tick = currentTick.getAsLong();

        Location eyes = shooter.getEyeLocation();
        LocationDto from = origin != null
                ? LocationDto.of(origin.world, origin.x, origin.y, origin.z)
                : LocationDto.of(eyes);
        float yaw = origin != null ? origin.yaw : eyes.getYaw();
        float pitch = origin != null ? origin.pitch : eyes.getPitch();
        byte[] weaponBytes = origin != null
                ? origin.weaponBytes
                : weaponBytes(shooter.getUniqueId(), event.getWeaponTitle(), event.getWeaponStack(), tick);

        Location at = victim.getLocation();
        double distance = at.getWorld() != null && at.getWorld().getUID().equals(from.world())
                ? Math.sqrt(square(at.getX() - from.x()) + square(at.getY() - from.y()) + square(at.getZ() - from.z()))
                : 0.0D;

        hits.store(new WeaponHit(shooter.getUniqueId(), victim.getUniqueId(), weaponBytes, projectile, from, distance, yaw, pitch, tick));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEnd(@NotNull ProjectileEndEvent event) {
        ShotOrigin origin = origins.remove(event.getProjectile());
        if (origin == null || origin.hitSomebody) return;

        Location end = origin.lastBlockHit != null ? origin.lastBlockHit : event.getLocation();
        if (end == null || end.getWorld() == null || !end.getWorld().getUID().equals(origin.world)) return;

        pipeline.submit(new ShotSegment(
                origin.shooter, origin.world,
                origin.x, origin.y, origin.z,
                end.getX(), end.getY(), end.getZ(),
                currentTick.getAsLong(), true,
                new ShotDetails(origin.weaponBytes, ItemBytes.none(), origin.yaw, origin.pitch)));
    }

    /** Shots remembered and not yet ended. */
    int shotsInFlight() {
        return origins.size();
    }

    /**
     * The weapon serialised at most once a second per shooter and title. Serialisation is the
     * expensive part of recording a shot, and a gun on full auto would otherwise pay it per round.
     */
    private byte @NotNull [] weaponBytes(@NotNull UUID shooter, @Nullable String title, @Nullable ItemStack stack, long tick) {
        CachedWeapon cached = weaponBytesByShooter.get(shooter);
        if (cached != null && cached.title.equals(String.valueOf(title)) && tick - cached.tick < WEAPON_BYTES_TTL_TICKS) {
            return cached.bytes;
        }
        byte[] bytes = ItemBytes.of(stack);
        weaponBytesByShooter.put(shooter, new CachedWeapon(String.valueOf(title), bytes, tick));
        return bytes;
    }

    private static double square(double value) {
        return value * value;
    }

    private record CachedWeapon(String title, byte[] bytes, long tick) {
    }

    /** What was known when the shot left the muzzle, plus what its flight reports before it ends. */
    private static final class ShotOrigin {
        final UUID shooter;
        final UUID world;
        final double x;
        final double y;
        final double z;
        final float yaw;
        final float pitch;
        final byte[] weaponBytes;
        volatile boolean hitSomebody;
        volatile @Nullable Location lastBlockHit;

        ShotOrigin(UUID shooter, UUID world, double x, double y, double z, float yaw, float pitch, byte[] weaponBytes) {
            this.shooter = shooter;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.weaponBytes = weaponBytes;
        }
    }
}
