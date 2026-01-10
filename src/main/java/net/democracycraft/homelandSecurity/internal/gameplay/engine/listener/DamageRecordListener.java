package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Responsible for converting Bukkit damage events into {@link DamageDto} and routing them into the fight system.
 */
public class DamageRecordListener implements Listener {

    private final FightManager fightManager;
    private final ProjectileShotListener projectileShotListener;

    public DamageRecordListener(@NotNull FightManager fightManager, @NotNull ProjectileShotListener projectileShotListener) {
        this.fightManager = Objects.requireNonNull(fightManager, "fightManager");
        this.projectileShotListener = Objects.requireNonNull(projectileShotListener, "projectileShotListener");
    }

    @EventHandler
    public void onEntityDamage(@NotNull EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent) return;
        if (!(event.getEntity() instanceof LivingEntity victimEntity)) return;
        if (!FightParticipants.isValid(victimEntity)) {
            return;
        }

        boolean hit = !event.isCancelled() && event.getFinalDamage() > 0.0;
        if (!hit) return;

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();
        boolean lethal = victimEntity.getHealth() - event.getFinalDamage() <= 0.0;

        DamageDto dto = AnonymousDamageDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal);
        FightRouting.recordDamage(fightManager, dto);
    }

    @EventHandler
    public void onEntityDamageByEntity(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victimEntity)) return;
        if (!FightParticipants.isValid(victimEntity)) {
            return;
        }

        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile) {
            handleProjectileDamage(event, victimEntity, projectile);
            return;
        }

        DamageDto dto = buildNonProjectileDamageDto(event, victimEntity, damager);
        if (dto == null) {
            return;
        }

        FightRouting.recordDamage(fightManager, dto);
    }

    private void handleProjectileDamage(@NotNull EntityDamageByEntityEvent event,
                                        @NotNull LivingEntity victimEntity,
                                        @NotNull Projectile projectile) {
        boolean hit = !event.isCancelled() && event.getFinalDamage() > 0.0;
        if (!hit) return;
        boolean lethal = victimEntity.getHealth() - event.getFinalDamage() <= 0.0;

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();

        ProjectileShotListener.ShotMeta shotMeta = projectileShotListener.getShotMeta(projectile.getUniqueId());

        byte[] weaponBytes = emptyBytes();
        byte[] projectileBytes;
        double distance = 0.0;
        double yaw = projectile.getLocation().getYaw();
        double pitch = projectile.getLocation().getPitch();

        if (shotMeta != null) {
            weaponBytes = shotMeta.weaponBytes();
            projectileBytes = shotMeta.projectileBytes();
            distance = safeDistance(shotMeta.origin(), victimEntity.getLocation());
            yaw = shotMeta.yaw();
            pitch = shotMeta.pitch();
        } else {
            ItemStack projItem = ProjectileShotListener.resolveProjectileItemStack(projectile);
            projectileBytes = serializeOrEmpty(projItem);
        }

        UUID attackerId = attackerUniqueIdFromProjectileSource(projectile.getShooter());
        if (attackerId != null && !FightParticipants.isValidId(attackerId, victimEntity.getWorld())) {
            return;
        }

        DamageDto dto;
        if (attackerId != null) {
            dto = ProjectileDamageDto.of(
                    timestamp,
                    attackerId,
                    victimId,
                    location,
                    true,
                    event.getFinalDamage(),
                    lethal,
                    weaponBytes,
                    projectileBytes,
                    distance,
                    yaw,
                    pitch
            );
        } else {
            dto = AnonymousProjectileDamageDto.of(
                    timestamp,
                    victimId,
                    location,
                    true,
                    event.getFinalDamage(),
                    lethal,
                    weaponBytes,
                    projectileBytes,
                    distance,
                    yaw,
                    pitch
            );
        }

        FightRouting.recordDamage(fightManager, dto);

        projectileShotListener.consumeShotMeta(projectile.getUniqueId());
    }

    private static double safeDistance(@NotNull LocationDto origin, @NotNull org.bukkit.Location current) {
        try {
            org.bukkit.Location o = origin.asBukkitLocation();
            if (o == null) return 0.0;
            return o.distance(current);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private @Nullable DamageDto buildNonProjectileDamageDto(@NotNull EntityDamageByEntityEvent event,
                                                            @NotNull LivingEntity victimEntity,
                                                            @NotNull Entity damager) {
        boolean hit = !event.isCancelled() && event.getFinalDamage() > 0.0;
        if (!hit) return null;

        // If the damager is a living entity, it must be a valid participant.
        if (damager instanceof LivingEntity livingDamager && !FightParticipants.isValid(livingDamager)) {
            return null;
        }

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();
        boolean lethal = victimEntity.getHealth() - event.getFinalDamage() <= 0.0;

        if (damager instanceof LivingEntity attacker) {
            UUID attackerId = attacker.getUniqueId();

            ItemStack inHand = attacker.getEquipment() == null ? null : attacker.getEquipment().getItemInMainHand();
            byte[] weaponBytes = serializeOrEmpty(inHand);

            // Log captured bytes
            if (weaponBytes.length > 0) {
                 net.democracycraft.homelandSecurity.HomelandSecurity.getInstance().getLogger().info(
                         "[DamageRecordListener] Captured weapon bytes for attacker " + attackerId + ": " + weaponBytes.length + " bytes");
            }

            return WeaponDamageDto.of(timestamp, attackerId, victimId, location, true, event.getFinalDamage(), lethal, weaponBytes);
        }

        String type = damager.getType().name();
        return EntityDamageDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal, type);
    }

    private static UUID attackerUniqueIdFromProjectileSource(ProjectileSource shooter) {
        if (shooter instanceof Entity shooterEntity) {
            return shooterEntity.getUniqueId();
        }
        return null;
    }

    private static byte[] serializeOrEmpty(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) return emptyBytes();
        try {
            return stack.serializeAsBytes();
        } catch (Throwable t) {
            return emptyBytes();
        }
    }

    private static byte @NotNull [] emptyBytes() {
        return new byte[0];
    }
}
