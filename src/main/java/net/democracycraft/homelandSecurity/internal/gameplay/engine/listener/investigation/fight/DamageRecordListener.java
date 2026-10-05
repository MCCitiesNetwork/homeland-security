package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardBlame;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardRules;
import net.democracycraft.homelandSecurity.internal.util.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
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
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Responsible for converting Bukkit damage events into {@link AttackDto} and routing them into the fight system.
 * <p>
 * The only place an attack is written from a damage event. A weapon plugin that knows more about a
 * hit than the Bukkit event carries - which item really fired it, from where, how far - says so
 * through the {@link WeaponHitContext}, and this listener asks it before it builds the record. Do
 * not add a second recording path from a weapon plugin's own event: that writes two attacks per
 * bullet.
 * <p>
 * It is also what tells {@link HazardBlame} of each hit, in the same call that writes it to the
 * fight, so the two cannot come to hold different hits. A hazard that then hurts the victim is
 * written as the hit of whoever put them in it.
 */
public class DamageRecordListener implements Listener {

    private final FightManager fightManager;
    private final FirstExchangeObserver firstExchanges;
    private final ProjectileShotListener projectileShotListener;
    private final WeaponHitContext weaponHits;
    private final LongSupplier currentTick;
    private final HazardBlame hazardBlame;

    private final Function<DamageSource, Hazard> hazards;

    /** Read through on every hit, never held: {@code /hs reload} swaps the config instance. */
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    /**
     * @param hazards which hazard dealt some damage, or null for damage that is not one;
     *                {@code Hazards::of} in production. Taken rather than called because reading a
     *                damage type takes a running server
     */
    public DamageRecordListener(@NotNull FightManager fightManager,
                                @NotNull FirstExchangeObserver firstExchanges,
                                @NotNull ProjectileShotListener projectileShotListener,
                                @NotNull WeaponHitContext weaponHits,
                                @NotNull LongSupplier currentTick,
                                @NotNull HazardBlame hazardBlame,
                                @NotNull Function<DamageSource, Hazard> hazards,
                                @NotNull Supplier<InvestigationLifecycleConfig> lifecycleConfig) {
        this.hazardBlame = Objects.requireNonNull(hazardBlame, "hazardBlame");
        this.hazards = Objects.requireNonNull(hazards, "hazards");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
        this.fightManager = Objects.requireNonNull(fightManager, "fightManager");
        this.firstExchanges = Objects.requireNonNull(firstExchanges, "firstExchanges");
        this.projectileShotListener = Objects.requireNonNull(projectileShotListener, "projectileShotListener");
        this.weaponHits = Objects.requireNonNull(weaponHits, "weaponHits");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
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

        // A fall after a fishing rod launched them, lava they were knocked into: the hazard has no
        // attacker of its own, and written as nobody's it left the death with nobody to name.
        Hazard hazard = hazards.apply(event.getDamageSource());
        Optional<HazardBlame.Contact> putThereBy = hazard == null
                ? Optional.empty()
                : hazardBlame.charge(victimId, hazard, currentTick.getAsLong(), HazardRules.from(lifecycleConfig));

        AttackDto dto = putThereBy.isPresent()
                ? HazardAttackDto.of(timestamp, putThereBy.get().attacker(), victimId, location,
                        event.getFinalDamage(), lethal, hazard, putThereBy.get().causeBytes())
                : AnonymousAttackDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal);
        FightRouting.recordDamage(fightManager, dto, firstExchanges);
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

        FightRouting.recordDamage(fightManager, dto, firstExchanges);

        // A player's own hit is what a hazard can be charged to. Anything else that landed - an
        // attack pet, a block of TNT - was not a player knocking them anywhere, and what it knocked
        // them into is not the doing of whoever hit them before it.
        if (damager instanceof Player && dto instanceof WeaponAttackDto weaponAttack) {
            hazardBlame.contact(victimEntity.getUniqueId(), weaponAttack.getAttackerUniqueIdentifier(),
                    weaponAttack.getWeaponBytes(), currentTick.getAsLong());
        } else {
            hazardBlame.interrupted(victimEntity.getUniqueId());
        }
    }

    private void handleProjectileDamage(@NotNull EntityDamageByEntityEvent event,
                                        @NotNull LivingEntity victimEntity,
                                        @NotNull Projectile projectile) {
        if (event.isCancelled()) return;
        // A snowball, an egg: it landed and dealt nothing. Not a hit, but not nothing either - see
        // recordHarmlessHit.
        boolean harmless = event.getFinalDamage() <= 0.0;
        boolean byPlayer = projectile.getShooter() instanceof Player;
        if (harmless && !(byPlayer && HazardRules.from(lifecycleConfig).enabled())) return;
        boolean lethal = false; // not knowable here; the death stamps it - see KillingBlows

        TimestampDto timestamp = TimestampDto.now();
        LocationDto location = LocationDto.of(victimEntity.getLocation());
        UUID victimId = victimEntity.getUniqueId();

        ProjectileShotListener.ShotMeta shotMeta = projectileShotListener.getShotMeta(projectile.getUniqueId());

        byte[] weaponBytes = ItemBytes.none();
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
            projectileBytes = ItemBytes.of(projItem);
        }

        UUID attackerId = attackerUniqueIdFromProjectileSource(projectile.getShooter());
        if (attackerId != null && !FightParticipants.isValidId(attackerId, victimEntity.getWorld())) {
            // A skeleton's arrow. Never recorded, but it did hit them.
            hazardBlame.interrupted(victimId);
            return;
        }

        // Hitting yourself with your own projectile is not an attack: it never enters the fight,
        // so a suicide leaves no attacker to build a case around.
        if (attackerId != null && attackerId.equals(victimId)) {
            hazardBlame.interrupted(victimId);
            return;
        }

        if (harmless) {
            recordHarmlessHit(ProjectileAttackDto.of(timestamp, attackerId, victimId, location, false, 0.0D, lethal,
                    weaponBytes, projectileBytes, distance, yaw, pitch));
            projectileShotListener.consumeShotMeta(projectile.getUniqueId());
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

        FightRouting.recordDamage(fightManager, dto, firstExchanges);

        if (byPlayer && attackerId != null) {
            hazardBlame.contact(victimId, attackerId, weaponBytes, currentTick.getAsLong());
        } else {
            hazardBlame.interrupted(victimId);
        }

        projectileShotListener.consumeShotMeta(projectile.getUniqueId());
    }

    /**
     * Records a hit by a player that landed and dealt no damage: a snowball, an egg, the pull of a
     * fishing rod, the blast of a wind charge. They move somebody without hurting them, which is
     * how somebody is put off a ledge.
     * <p>
     * Filed the way a missed shot is, as not having hit. So it is never a share of the damage and
     * never the killing blow, and it still counts as having started something: self-defence reads
     * who struck first off the order of the records, and without this one the first record between
     * a fisher and their victim was the victim hitting back on the way down.
     * <p>
     * Here, and called by the listener that sees the pull and the blast, so that there stays one
     * place an attack is written and one place the hazard rule is told of it.
     */
    void recordHarmlessHit(@NotNull ProjectileAttackDto hit) {
        FightRouting.recordDamage(fightManager, hit, firstExchanges);
        hazardBlame.contact(hit.getVictimUniqueIdentifier(), hit.getAttackerUniqueIdentifier(),
                hit.getWeaponBytes(), currentTick.getAsLong());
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
            // A creature's hit is not recorded, but it landed: what it knocks them into is not the
            // doing of the player who hit them before it.
            hazardBlame.interrupted(victimEntity.getUniqueId());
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

            // A weapon plugin that reported this hit knows the item that really dealt it - the
            // hand it was fired from, before any swap - and for a shot, where it was fired from.
            Optional<WeaponHit> reported = weaponHits.consume(attackerId, victimId, currentTick.getAsLong());
            if (reported.isPresent()) {
                WeaponHit weaponHit = reported.get();
                if (weaponHit.projectile()) {
                    // No projectile bytes: a bullet is not an item. Empty is what the mapper and
                    // the menus already tolerate.
                    return ProjectileAttackDto.of(timestamp, attackerId, victimId, location, true, event.getFinalDamage(), lethal,
                            weaponHit.weaponBytes(), ItemBytes.none(), weaponHit.distance(), weaponHit.yaw(), weaponHit.pitch());
                }
                return WeaponAttackDto.of(timestamp, attackerId, victimId, location, true, event.getFinalDamage(), lethal, weaponHit.weaponBytes());
            }

            ItemStack inHand = attacker.getEquipment() == null ? null : attacker.getEquipment().getItemInMainHand();
            byte[] weaponBytes = ItemBytes.of(inHand);

            // Not logged: this runs on every hit landed anywhere on the server. What the weapon
            // became is reported once, when the death turns the fight into an investigation.
            return WeaponAttackDto.of(timestamp, attackerId, victimId, location, true, event.getFinalDamage(), lethal, weaponBytes);
        }

        String type = damager.getType().name();
        return EntityAttackDto.of(timestamp, victimId, location, true, event.getFinalDamage(), lethal, type);
    }

    private static UUID attackerUniqueIdFromProjectileSource(ProjectileSource shooter) {
        if (shooter instanceof Entity shooterEntity) {
            return shooterEntity.getUniqueId();
        }
        return null;
    }
}
