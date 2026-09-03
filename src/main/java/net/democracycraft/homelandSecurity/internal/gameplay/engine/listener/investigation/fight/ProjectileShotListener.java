package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.checkerframework.checker.units.qual.A;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Responsible for tracking projectile launches and turning projectile misses into {@link AttackDto} records.
 */
public class ProjectileShotListener implements Listener {

    private final Map<UUID, ShotMeta> shotsByProjectile = new ConcurrentHashMap<>();

    private final FightManager fightManager;

    /** Radius (blocks) used to assign a victim to a projectile miss. */
    private static final double PROJECTILE_MISS_VICTIM_RADIUS = 6.0;

    private final @NotNull HomelandSecurity plugin;

    public ProjectileShotListener(@NotNull FightManager fightManager, @NotNull HomelandSecurity plugin) {
        this.fightManager = fightManager;
        this.plugin = plugin;
    }

    @EventHandler
    public void onProjectileLaunch(@NotNull ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        ProjectileSource shooter = projectile.getShooter();

        UUID projectileId = projectile.getUniqueId();

        UUID attackerId = null;
        if (shooter instanceof Entity se) {
            UUID shooterId = se.getUniqueId();
            if (FightParticipants.isValid(se)) {
                attackerId = shooterId;
            }
        }

        byte[] weaponBytes = emptyBytes();
        ItemStack inHand;
        if (shooter instanceof LivingEntity livingEntity) {
            inHand = livingEntity.getEquipment() == null ? null : livingEntity.getEquipment().getItemInMainHand();
            weaponBytes = serializeOrEmpty(inHand);
        }

        ItemStack projectileItem = resolveProjectileItemStack(projectile);
        byte[] projectileBytes = serializeOrEmpty(projectileItem);

        Location origin = projectile.getLocation();
        float yaw = (shooter instanceof Entity se) ? se.getLocation().getYaw() : origin.getYaw();
        float pitch = (shooter instanceof Entity se) ? se.getLocation().getPitch() : origin.getPitch();

        // Not logged: every arrow, snowball and egg thrown on the server passes through here.
        shotsByProjectile.put(projectileId, new ShotMeta(attackerId, weaponBytes, projectileBytes, LocationDto.of(origin), yaw, pitch));
    }

    @EventHandler
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        UUID projectileId = projectile.getUniqueId();
        ShotMeta meta = shotsByProjectile.get(projectileId);
        if (meta == null) return;

        if (event.getHitEntity() != null) return;

        // Launches are still cached with this off: a projectile that hits somebody is recorded by
        // DamageRecordListener, and it reads the weapon, origin, yaw and pitch back out of the shot
        // it was fired from. Only the miss, and the guess at who it was near, is dropped.
        if (!areProjectileMissesEnabled()) {
            shotsByProjectile.remove(projectileId);
            return;
        }

        UUID victimId = resolveVictimForMiss(meta, projectile.getLocation());
        if (victimId == null) {
            shotsByProjectile.remove(projectileId);
            return;
        }

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(projectile.getLocation());
        double distance = distanceSafe(meta.origin(), projectile.getLocation());

        AttackDto dto;
        if (meta.attackerId() != null) {
            dto = ProjectileAttackDto.of(
                    timestamp,
                    meta.attackerId(),
                    victimId,
                    location,
                    false,
                    0.0,
                    false,
                    meta.weaponBytes(),
                    meta.projectileBytes(),
                    distance,
                    meta.yaw(),
                    meta.pitch()
            );
        } else {
            dto = AnonymousProjectileAttackDto.of(
                    timestamp,
                    victimId,
                    location,
                    false,
                    0.0,
                    false,
                    meta.weaponBytes(),
                    meta.projectileBytes(),
                    distance,
                    meta.yaw(),
                    meta.pitch()
            );
        }

        FightRouting.recordDamage(fightManager, dto);
        shotsByProjectile.remove(projectileId);
    }

    private boolean areProjectileMissesEnabled() {
        try {
            return plugin.getInvestigationLifecycleConfig().areProjectileMissesEnabled();
        } catch (IllegalStateException configNotLoaded) {
            return true;
        }
    }

    @Nullable
    ShotMeta getShotMeta(@NotNull UUID projectileId) {
        return shotsByProjectile.get(projectileId);
    }

    void consumeShotMeta(@NotNull UUID projectileId) {
        shotsByProjectile.remove(projectileId);
    }

    /**
     * Who a missed shot is recorded against, or nobody.
     * <p>
     * Everything here is bounded by {@link #PROJECTILE_MISS_VICTIM_RADIUS} of where the arrow
     * actually landed. It used to prefer anyone the shooter was already fighting, checked only for
     * being in the same world, and consulted the distance afterwards - so a miss could be credited
     * to a player nowhere near where the arrow came down.
     * <p>
     * A miss cannot make anyone a suspect, since blame counts only hits that landed. It can still do
     * damage: recording one updates the fight's last-attack location, which is the value the
     * distance rule uses to decide whether a later hit belongs to the same fight. Credited to
     * somebody far away, a miss drags the fight across the map and undoes that rule.
     * <p>
     * Someone the shooter is already fighting is still preferred over a bystander who merely happens
     * to be standing near the impact - but only among candidates close enough to be plausible.
     */
    private @Nullable UUID resolveVictimForMiss(@NotNull ShotMeta meta, @NotNull Location impact) {
        UUID attackerId = meta.attackerId();
        if (attackerId != null) {
            for (FightDto fight : fightManager.getFightsByAttacker(attackerId)) {
                for (AttackDto attackDto : fight.getAttacks()) {
                    UUID victimId = attackDto.getVictimUniqueIdentifier();
                    if (victimId.equals(attackerId)) {
                        continue; // a miss can never make the shooter their own victim
                    }
                    if (isNearImpact(victimId, impact)) {
                        return victimId;
                    }
                }
            }
        }

        LivingEntity nearest = findNearestValidVictim(impact, attackerId);
        return nearest != null ? nearest.getUniqueId() : null;
    }

    /** Whether this participant is a valid target standing close enough to where the shot landed. */
    private static boolean isNearImpact(@NotNull UUID entityId, @NotNull Location impact) {
        World world = impact.getWorld();
        if (world == null) {
            return false;
        }
        Entity entity = world.getEntity(entityId);
        if (entity == null || !FightParticipants.isValid(entity)) {
            return false;
        }
        if (!entity.getWorld().equals(world)) {
            return false;
        }
        double radiusSquared = PROJECTILE_MISS_VICTIM_RADIUS * PROJECTILE_MISS_VICTIM_RADIUS;
        return entity.getLocation().distanceSquared(impact) <= radiusSquared;
    }

    /**
     * The shooter is excluded from being their own nearest victim on purpose: an ender pearl
     * lands exactly where its thrower teleports to, so without this every pearl throw filed a
     * self-directed attack - and its fall damage then read as a murder of oneself. The same
     * holds for any projectile landing at the shooter's feet.
     */
    private static @Nullable LivingEntity findNearestValidVictim(@NotNull Location location, @Nullable UUID excludedShooterId) {
        if (location.getWorld() == null) return null;

        double radiusSquared = ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS * ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS;
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;

        for (Entity entity : location.getWorld().getNearbyEntities(location, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS)) {
            if (!(entity instanceof LivingEntity livingEntity)) continue;
            if (!FightParticipants.isValid(livingEntity)) continue;
            if (excludedShooterId != null && livingEntity.getUniqueId().equals(excludedShooterId)) continue;

            double distanceSquared = entity.getLocation().distanceSquared(location);
            if (distanceSquared <= radiusSquared && distanceSquared < best) {
                best = distanceSquared;
                nearest = livingEntity;
            }
        }

        return nearest;
    }

    private static double distanceSafe(@NotNull LocationDto origin, @NotNull Location current) {
        try {
            Location originBukkitLocation = origin.asBukkitLocation();
            if (originBukkitLocation == null) return 0.0;
            return originBukkitLocation.distance(current);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private static byte[] serializeOrEmpty(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) return emptyBytes();
        try {
            return stack.serializeAsBytes();
        } catch (Throwable t) {
            return emptyBytes();
        }
    }

    @Contract(value = " -> new", pure = true)
    private static byte @NotNull [] emptyBytes() {
        return new byte[0];
    }

    static ItemStack resolveProjectileItemStack(@NotNull Projectile projectile) {
        if(projectile instanceof ThrowableProjectile throwableProjectile){
            return throwableProjectile.getItem();
        }else if (projectile instanceof AbstractArrow abstractArrow){
            return abstractArrow.getItemStack();
        }else{
            var item = projectile.getPickItemStack();
            item.setAmount(1);
            return item;
        }
    }
    record ShotMeta(
            @Nullable UUID attackerId,
            byte[] weaponBytes,
            byte[] projectileBytes,
            @NotNull LocationDto origin,
            float yaw,
            float pitch
    ) {}
}
