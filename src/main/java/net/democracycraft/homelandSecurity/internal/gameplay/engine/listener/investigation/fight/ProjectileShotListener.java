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
                for (AttackDto attackDto : fight.getAttacks()) {
                    UUID victimId = attackDto.getVictimUniqueIdentifier();
                    if (FightParticipants.isValidId(victimId, impact.getWorld())) {
                        return victimId;
                    }
                }
            }
        }

        LivingEntity nearest = findNearestValidVictim(impact);
        return nearest != null ? nearest.getUniqueId() : null;
    }

    private static @Nullable LivingEntity findNearestValidVictim(@NotNull Location location) {
        if (location.getWorld() == null) return null;

        double radiusSquared = ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS * ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS;
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;

        for (Entity entity : location.getWorld().getNearbyEntities(location, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS, ProjectileShotListener.PROJECTILE_MISS_VICTIM_RADIUS)) {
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
