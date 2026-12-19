package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Tells {@link ProjectileShots} of each vanilla projectile fired and each that lands: what it was
 * fired with as it leaves, and where it came down. The shots themselves, and every rule about them,
 * are {@link ProjectileShots}'.
 */
public final class ProjectileShotListener implements Listener {

    private final @NotNull ProjectileShots shots;
    private final @NotNull LongSupplier currentTick;

    public ProjectileShotListener(@NotNull ProjectileShots shots, @NotNull LongSupplier currentTick) {
        this.shots = Objects.requireNonNull(shots, "shots");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
    }

    @EventHandler
    public void onProjectileLaunch(@NotNull ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        ProjectileSource shooter = projectile.getShooter();
        Optional<Entity> shooterEntity = ProjectileShots.shooterOf(projectile);

        Optional<UUID> attackerId = shooterEntity.filter(FightParticipants::isValid).map(Entity::getUniqueId);
        // Asked as it is fired, while the shooter is there to ask: a llama's spit is its owner's.
        Optional<UUID> answering = shooterEntity.flatMap(WhoAnswers::forAttacker);

        byte[] weaponBytes = ItemBytes.none();
        if (shooter instanceof LivingEntity livingEntity && livingEntity.getEquipment() != null) {
            weaponBytes = ItemBytes.of(livingEntity.getEquipment().getItemInMainHand());
        }
        byte[] projectileBytes = ProjectileShots.resolveProjectileItemStack(projectile).map(ItemBytes::of).orElseGet(ItemBytes::none);

        Location origin = projectile.getLocation();
        Location aim = shooterEntity.map(Entity::getLocation).orElse(origin);

        // Not logged: every arrow, snowball and egg thrown on the server passes through here.
        shots.launched(projectile, new ProjectileShots.ShotMeta(attackerId, answering, weaponBytes, projectileBytes,
                LocationDto.of(origin), aim.getYaw(), aim.getPitch(), currentTick.getAsLong()));
    }

    /** At MONITOR and only when nothing refused it: a cancelled hit lets the projectile fly on, and reached nobody. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        // A hit on an entity is recorded by the FightRecorder from the damage event that follows,
        // and it reads the weapon, origin, yaw and pitch back out of the shot it was fired from.
        shots.landed(projectile, Optional.ofNullable(event.getHitEntity()), currentTick.getAsLong());
    }
}
