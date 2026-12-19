package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms;

import me.deecaad.weaponmechanics.weapon.damage.ProjectileDamageSource;
import me.deecaad.weaponmechanics.weapon.damage.WeaponDamageSource;
import me.deecaad.weaponmechanics.weapon.damage.WeaponDamageType;
import me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.WeaponProjectile;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileEndEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitBlockEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitEntityEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponDamageEntityEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightParticipants;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.WeaponHit;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotVolley;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotVolleys;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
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

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Listens to WeaponMechanics and translates what it says into what the fight recorder understands.
 * <p>
 * The only class allowed to import {@code me.deecaad}. Every handler runs on the main thread:
 * WeaponMechanics' events are synchronous, and Paper calls a synchronous event nowhere else unless
 * the server is stopping, so the maps here are plain. Each handler copies numbers and enqueues; none of them looks up an entity
 * beyond the one the event hands it, serialises an item more than once a second per shooter, or
 * touches fight state. That keeps the main thread's cost of a shootout small, and it is the rule
 * to hold any future handler to.
 * <ul>
 *   <li>A shot is remembered by its projectile: launch point, angles, weapon bytes.</li>
 *   <li>A hit stores a {@link WeaponHit} for the damage event WeaponMechanics fires next, so the
 *       one recording path builds the attack with the right item, distance and direction.</li>
 *   <li>A projectile that ends without hitting anything becomes a {@link ShotSegment} for the
 *       intent worker, which decides off the main thread who it was aimed at.</li>
 * </ul>
 * Recording from these events directly would write two attacks per bullet. Do not.
 */
public final class WeaponMechanicsShotListener implements Listener {

    /**
     * How long one serialisation of a shooter's weapon is reused. The ammo count in the item changes every shot; a display copy a few rounds off does not
     * matter.
     */
    private static final long WEAPON_BYTES_TTL_TICKS = 20L;

    private final @NotNull PendingWeaponHits hits;
    private final @NotNull ShotIntentPipeline pipeline;
    private final @NotNull LongSupplier currentTick;

    /** Weak keys: a projectile has no id, dies on its own, and WeaponMechanics keeps the only strong reference. */
    private final @NotNull Map<WeaponProjectile, ShotOrigin> origins = new WeakHashMap<>();
    /** The pellets of one blast, each a projectile of its own. */
    private final @NotNull ShotVolleys volleys = new ShotVolleys();
    private final @NotNull Map<UUID, CachedWeapon> weaponBytesByShooter = new HashMap<>();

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
        ItemStack weapon = projectile.getWeaponStack();
        String title = String.valueOf(projectile.getWeaponTitle());
        byte[] weaponBytes = weapon == null
                ? weaponBytes(shooter.getUniqueId(), title, tick)
                : weaponBytes(shooter.getUniqueId(), title, weapon, tick);
        origins.put(projectile, new ShotOrigin(shooter.getUniqueId(), world.getUID(),
                launch.getX(), launch.getY(), launch.getZ(), eyes.getYaw(), eyes.getPitch(), weaponBytes, tick,
                volleys.fired(shooter.getUniqueId(), tick)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitEntity(@NotNull ProjectileHitEntityEvent event) {
        ShotOrigin origin = origins.get(event.getProjectile());
        if (origin == null) return;
        origin.hitSomething = true;
        FightParticipants.sideOf(event.getEntity())
                .filter(side -> !side.equals(origin.shooter))
                .ifPresent(origin.volley::touched);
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
        byte[] weaponBytes = origin != null ? origin.weaponBytes : weaponBytes(shooter.getUniqueId(), event, tick);

        Location at = victim.getLocation();
        double distance = at.getWorld() != null && at.getWorld().getUID().equals(from.world())
                ? Math.sqrt(square(at.getX() - from.x()) + square(at.getY() - from.y()) + square(at.getZ() - from.z()))
                : 0.0D;

        hits.store(new WeaponHit(shooter.getUniqueId(), victim.getUniqueId(), weaponBytes, projectile, from, distance, yaw, pitch, tick));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEnd(@NotNull ProjectileEndEvent event) {
        ShotOrigin origin = origins.remove(event.getProjectile());
        if (origin == null) return;
        origin.volley.ended();
        // Who the rest of its blast reached is asked when the miss is recorded, which waits for the volley.
        if (origin.hitSomething) return;

        Location end = origin.lastBlockHit != null ? origin.lastBlockHit : event.getLocation();
        if (end == null || end.getWorld() == null || !end.getWorld().getUID().equals(origin.world)) return;

        pipeline.submit(new ShotSegment(
                origin.shooter, origin.world,
                origin.x, origin.y, origin.z,
                end.getX(), end.getY(), end.getZ(),
                currentTick.getAsLong(), true,
                // Fired when it left the muzzle, not when it ended: a slow round still in flight when
                // its shooter died is a miss of the life that ended, not of the one they came back to.
                new ShotDetails(origin.weaponBytes, ItemBytes.none(), origin.yaw, origin.pitch, OptionalLong.of(origin.firedTick),
                        origin.volley)));
    }

    /** Shots remembered and not yet ended. */
    int shotsInFlight() {
        return origins.size();
    }

    /**
     * The weapon serialised at most once a second per shooter and title. Serialisation is the
     * expensive part of recording a shot, and a gun on full auto would otherwise pay it per round.
     */
    private byte @NotNull [] weaponBytes(@NotNull UUID shooter, @NotNull WeaponDamageEntityEvent event, long tick) {
        ItemStack weapon = event.getWeaponStack();
        String title = String.valueOf(event.getWeaponTitle());
        return weapon == null ? weaponBytes(shooter, title, tick) : weaponBytes(shooter, title, weapon, tick);
    }

    private byte @NotNull [] weaponBytes(@NotNull UUID shooter, @NotNull String title, @NotNull ItemStack stack, long tick) {
        return weaponBytes(shooter, title, () -> ItemBytes.of(stack), tick);
    }

    /** A weapon with no item to serialise: what the shooter held is unknown. */
    private byte @NotNull [] weaponBytes(@NotNull UUID shooter, @NotNull String title, long tick) {
        return weaponBytes(shooter, title, ItemBytes::none, tick);
    }

    private byte @NotNull [] weaponBytes(@NotNull UUID shooter, @NotNull String title, @NotNull Supplier<byte[]> serialise, long tick) {
        CachedWeapon cached = weaponBytesByShooter.get(shooter);
        if (cached != null && cached.title.equals(title) && tick - cached.tick < WEAPON_BYTES_TTL_TICKS) {
            return cached.bytes;
        }
        byte[] bytes = serialise.get();
        weaponBytesByShooter.put(shooter, new CachedWeapon(title, bytes, tick));
        return bytes;
    }

    private static double square(double value) {
        return value * value;
    }

    private record CachedWeapon(@NotNull String title, byte @NotNull [] bytes, long tick) {
    }

    /** What was known when the shot left the muzzle, plus what its flight reports before it ends. */
    private static final class ShotOrigin {
        final @NotNull UUID shooter;
        final @NotNull UUID world;
        final double x;
        final double y;
        final double z;
        final float yaw;
        final float pitch;
        final byte @NotNull [] weaponBytes;
        /** The tick it left the muzzle on. */
        final long firedTick;
        /** What it was fired together with: the rest of a shotgun's pellets. */
        final @NotNull ShotVolley volley;
        /** Whether this one projectile hit any entity, a mob included: then it is no miss of its own. */
        boolean hitSomething;
        @Nullable Location lastBlockHit;

        ShotOrigin(@NotNull UUID shooter, @NotNull UUID world, double x, double y, double z, float yaw, float pitch, byte @NotNull [] weaponBytes,
                   long firedTick, @NotNull ShotVolley volley) {
            this.shooter = shooter;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.weaponBytes = weaponBytes;
            this.firedTick = firedTick;
            this.volley = volley;
        }
    }
}
