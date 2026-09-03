package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import org.bukkit.Location;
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

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Responsible for converting Bukkit damage events into {@link AttackDto} and routing them into the fight system.
 */
public class DamageRecordListener implements Listener {

    private final FightManager fightManager;
    private final ProjectileShotListener projectileShotListener;
    // cache of captured weapon bytes to reduce memory overhead
    private final List<byte[]> capturedWeaponBytes = new CopyOnWriteArrayList<>();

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
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows



        AttackDto dto = AnonymousAttackDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal);
        FightRouting.recordDamage(fightManager, dto);
    }

    @EventHandler
    public void onEntityDamageByEntity(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victimEntity)) return;
        if (!FightParticipants.isValid(victimEntity)) return;

        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile) {
            handleProjectileDamage(event, victimEntity, projectile);
            return;
        }

        AttackDto dto = buildNonProjectileDamageDto(event, victimEntity, damager);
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
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows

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
            weaponBytes = cacheBytes(shotMeta.weaponBytes());
            projectileBytes = cacheBytes(shotMeta.projectileBytes());
            distance = safeDistance(shotMeta.origin(), victimEntity.getLocation());
            yaw = shotMeta.yaw();
            pitch = shotMeta.pitch();
        } else {
            ItemStack projItem = ProjectileShotListener.resolveProjectileItemStack(projectile);
            projectileBytes = cacheBytes(serializeOrEmpty(projItem));
        }

        UUID attackerId = attackerUniqueIdFromProjectileSource(projectile.getShooter());
        if (attackerId != null && !FightParticipants.isValidId(attackerId, victimEntity.getWorld())) {
            return;
        }

        // Hitting yourself with your own projectile is not an attack: it never enters the fight,
        // so a suicide leaves no attacker to build a case around.
        if (attackerId != null && attackerId.equals(victimId)) {
            return;
        }

        AttackDto dto;
        if (attackerId != null) {
            dto = ProjectileAttackDto.of(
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
            dto = AnonymousProjectileAttackDto.of(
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

    private static double safeDistance(@NotNull LocationDto origin, @NotNull Location current) {
        try {
            Location originBukkitLocation = origin.asBukkitLocation();
            if (originBukkitLocation == null) return 0.0;
            return originBukkitLocation.distance(current);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    private @Nullable AttackDto buildNonProjectileDamageDto(@NotNull EntityDamageByEntityEvent event,
                                                            @NotNull LivingEntity victimEntity,
                                                            @NotNull Entity damager) {
        boolean hit = !event.isCancelled() && event.getFinalDamage() > 0.0;
        if (!hit) return null;

        // If the damager is a living entity, it must be a valid participant
        if (damager instanceof LivingEntity livingDamager && !FightParticipants.isValid(livingDamager)) {
            return null;
        }

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows

        if (damager instanceof LivingEntity attacker) {
            UUID attackerId = attacker.getUniqueId();

            // Self-damage is not an attack, whatever shape it takes.
            if (attackerId.equals(victimId)) {
                return null;
            }

            ItemStack inHand = attacker.getEquipment() == null ? null : attacker.getEquipment().getItemInMainHand();
            byte[] rawBytes = serializeOrEmpty(inHand);
            byte[] weaponBytes = cacheBytes(rawBytes);

            // Not logged: this runs on every hit landed anywhere on the server. What the weapon
            // became is reported once, when the death turns the fight into an investigation.
            return WeaponAttackDto.of(timestamp, attackerId, victimId, location, true, event.getFinalDamage(), lethal, weaponBytes);
        }

        String type = damager.getType().name();
        return EntityAttackDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal, type);
    }

    /**
     * Caches byte arrays to ensure that AttackDto instances reusing the same item data point to the same memory object.
     * This reduces memory overhead for frequent identical items
     *
     * @param freshBytes The byte array to cache
     * @return The cached byte array instance if found, otherwise the fresh instance (which is then cached)
     */
    private byte[] cacheBytes(byte[] freshBytes) {
        if (freshBytes == null) return emptyBytes();
        if (freshBytes.length == 0) return freshBytes;

        for (byte[] cached : capturedWeaponBytes) {
            if (Arrays.equals(cached, freshBytes)) {
                return cached;
            }
        }

        capturedWeaponBytes.add(freshBytes);
        return freshBytes;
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
