package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Bukkit;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Responsible for tracking projectile launches and turning projectile misses into {@link DamageDto} records.
 */
public class ProjectileShotListener implements Listener {

    private final Map<UUID, ShotMeta> shotsByProjectile = new ConcurrentHashMap<>();

    private final FightManager fightManager;

    /** Radius (blocks) used to assign a victim to a projectile miss. */
    private static final double PROJECTILE_MISS_VICTIM_RADIUS = 6.0;

    public ProjectileShotListener(@NotNull FightManager fightManager) {
        this.fightManager = fightManager;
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

        shotsByProjectile.put(projectileId, new ShotMeta(attackerId, weaponBytes, projectileBytes, LocationDto.of(origin), yaw, pitch));

        // debug
        Bukkit.getLogger().info("[HomelandSecurity] [ProjectileShotListener] launch projectile=" + projectile.getType()
                + " id=" + projectileId
                + " attacker=" + (attackerId == null ? "anonymous" : attackerId)
                + " weaponBytes=" + weaponBytes.length
                + " projectileBytes=" + projectileBytes.length
        );
    }

    @EventHandler
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        UUID projectileId = projectile.getUniqueId();
        ShotMeta meta = shotsByProjectile.get(projectileId);
        if (meta == null) return;

        if (event.getHitEntity() != null) return;

        UUID victimId = resolveVictimForMiss(meta, projectile.getLocation());
        if (victimId == null) {
            // debug

            Bukkit.getLogger().info("[HomelandSecurity] [ProjectileShotListener] miss discarded, no victim found projectile=" + projectile.getType() + " id=" + projectileId);
            shotsByProjectile.remove(projectileId);
            return;
        }

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(projectile.getLocation());
        double distance = distanceSafe(meta.origin(), projectile.getLocation());

        DamageDto dto;
        if (meta.attackerId() != null) {
            dto = ProjectileDamageDto.of(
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
            dto = AnonymousProjectileDamageDto.of(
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

        Bukkit.getLogger().info("[HomelandSecurity] [ProjectileShotListener] miss recorded projectile=" + projectile.getType()
                + " id=" + projectileId
                + " attacker=" + (meta.attackerId() == null ? "anonymous" : meta.attackerId())
                + " victim=" + victimId
                + " distance=" + String.format(java.util.Locale.ROOT, "%.2f", distance)
                + " weaponBytes=" + meta.weaponBytes().length
                + " projectileBytes=" + meta.projectileBytes().length);

        FightRouting.recordDamage(fightManager, dto);
        shotsByProjectile.remove(projectileId);
    }

    @Nullable
    ShotMeta getShotMeta(@NotNull UUID projectileId) {
        return shotsByProjectile.get(projectileId);
    }

    void consumeShotMeta(@NotNull UUID projectileId) {
        shotsByProjectile.remove(projectileId);
    }

    private @Nullable UUID resolveVictimForMiss(@NotNull ShotMeta meta, @NotNull Location impact) {
        // Prefer an existing fight victim for the attacker.
        UUID attackerId = meta.attackerId();
        if (attackerId != null) {
            for (FightDto fight : fightManager.getFightsByAttacker(attackerId)) {
                for (DamageDto damageDto : fight.getAttacks()) {
                    UUID victimId = damageDto.getVictimUniqueIdentifier();
                    if (FightParticipants.isValidId(victimId, impact.getWorld())) {
                        return victimId;
                    }
                }
            }
        }

        LivingEntity nearest = findNearestValidVictim(impact, PROJECTILE_MISS_VICTIM_RADIUS);
        return nearest != null ? nearest.getUniqueId() : null;
    }

    private static @Nullable LivingEntity findNearestValidVictim(@NotNull Location location, double radius) {
        if (location.getWorld() == null) return null;

        double radiusSquared = radius * radius;
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;

        for (Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity livingEntity)) continue;
            if (!FightParticipants.isValid(livingEntity)) continue;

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
        return switch (projectile) {
            case Trident trident -> trident.getItemStack();
            case Snowball snowball -> snowball.getItem();
            case Egg egg -> egg.getItem();
            case EnderPearl enderPearl -> enderPearl.getItem();
            case SpectralArrow spectralArrow -> spectralArrow.getItemStack();
            case Arrow arrow -> arrow.getItemStack();
            case Fireball ignored -> new ItemStack(Material.FIRE_CHARGE, 1);
            default -> new ItemStack(Material.AIR);
        };
    }


    record ShotMeta(UUID attackerId, byte[] weaponBytes, byte[] projectileBytes, LocationDto origin, float yaw, float pitch) {}
}
