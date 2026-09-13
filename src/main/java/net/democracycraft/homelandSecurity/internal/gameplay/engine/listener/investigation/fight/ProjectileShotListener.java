package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotDetails;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotSegment;
import net.democracycraft.homelandSecurity.internal.util.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrowableProjectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Tracks vanilla projectiles from launch to landing, so a hit can be recorded with the weapon and
 * angles it was fired with, and a miss can be judged on the path the projectile actually flew.
 * <p>
 * An arrow's destination is not known when it leaves the bow and its target has a second or two
 * to move, so a miss is not judged once at the end: {@link #sampleInFlight} hands the intent
 * worker the stretch each arrow flew since last tick, and the worker tests every stretch against
 * where everyone stood at that moment. That is the corridor. The final stretch, to the block it
 * hit, goes on {@link ProjectileHitEvent}. A projectile that never lands - despawned, removed,
 * unloaded with its chunk - is forgotten after {@link #MAX_FLIGHT_TICKS}, which the old cache
 * never did.
 * <p>
 * Nothing here decides who the miss was aimed at, records anything, or reads fight state. Those
 * happen on the main thread in {@link ShotIntentTicker}, from what the worker hands back.
 */
public class ProjectileShotListener implements Listener {

    /** Longer than any arrow flies. An entry older than this belongs to a projectile that never landed. */
    static final long MAX_FLIGHT_TICKS = 200L;

    /** A stretch shorter than this is a projectile at rest, not a flight worth judging. */
    private static final double MIN_STRETCH_BLOCKS = 0.05D;

    private final Map<UUID, TrackedShot> shotsByProjectile = new ConcurrentHashMap<>();
    private final ShotIntentPipeline pipeline;
    private final LongSupplier currentTick;

    public ProjectileShotListener(@NotNull ShotIntentPipeline pipeline, @NotNull LongSupplier currentTick) {
        this.pipeline = pipeline;
        this.currentTick = currentTick;
    }

    @EventHandler
    public void onProjectileLaunch(@NotNull ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        ProjectileSource shooter = projectile.getShooter();

        UUID attackerId = null;
        if (shooter instanceof Entity shooterEntity && FightParticipants.isValid(shooterEntity)) {
            attackerId = shooterEntity.getUniqueId();
        }

        byte[] weaponBytes = ItemBytes.none();
        if (shooter instanceof LivingEntity livingEntity && livingEntity.getEquipment() != null) {
            weaponBytes = ItemBytes.of(livingEntity.getEquipment().getItemInMainHand());
        }
        byte[] projectileBytes = ItemBytes.of(resolveProjectileItemStack(projectile));

        Location origin = projectile.getLocation();
        float yaw = (shooter instanceof Entity shooterEntity) ? shooterEntity.getLocation().getYaw() : origin.getYaw();
        float pitch = (shooter instanceof Entity shooterEntity) ? shooterEntity.getLocation().getPitch() : origin.getPitch();

        // Not logged: every arrow, snowball and egg thrown on the server passes through here.
        ShotMeta meta = new ShotMeta(attackerId, weaponBytes, projectileBytes, LocationDto.of(origin), yaw, pitch);
        shotsByProjectile.put(projectile.getUniqueId(), new TrackedShot(projectile, meta, currentTick.getAsLong()));
    }

    @EventHandler
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        UUID projectileId = projectile.getUniqueId();
        TrackedShot tracked = shotsByProjectile.get(projectileId);
        if (tracked == null) return;

        // A hit is recorded by DamageRecordListener from the damage event that follows, and it
        // reads the weapon, origin, yaw and pitch back out of the shot it was fired from.
        if (event.getHitEntity() != null) return;

        submitStretch(tracked, projectile.getLocation(), currentTick.getAsLong());
        shotsByProjectile.remove(projectileId);
    }

    /**
     * Main thread, once a tick. Hands the worker the stretch each projectile with a player behind it
     * flew since the last call, and forgets projectiles that are gone or have flown too long to
     * still be flying.
     */
    void sampleInFlight(long tick) {
        Iterator<TrackedShot> shots = shotsByProjectile.values().iterator();
        while (shots.hasNext()) {
            TrackedShot tracked = shots.next();
            if (!tracked.projectile.isValid() || tick - tracked.launchedAtTick > MAX_FLIGHT_TICKS) {
                shots.remove();
                continue;
            }
            // Nobody to credit a miss to - a dispenser's arrow, a skeleton's. Kept only so a hit it
            // lands is recorded with what was fired, which needs no sampling.
            if (tracked.meta.attackerId() == null) continue;
            submitStretch(tracked, tracked.projectile.getLocation(), tick);
        }
    }

    private void submitStretch(@NotNull TrackedShot tracked, @NotNull Location now, long tick) {
        ShotMeta meta = tracked.meta;
        if (meta.attackerId() == null || now.getWorld() == null) {
            // Nobody to credit a miss to - a dispenser's arrow - or nowhere to judge it. Still
            // tracked, so a hit it lands is recorded with what was fired.
            tracked.moveTo(now);
            return;
        }
        UUID world = now.getWorld().getUID();
        if (!world.equals(tracked.lastWorld)) {
            tracked.moveTo(now);
            return;
        }
        double dx = now.getX() - tracked.lastX;
        double dy = now.getY() - tracked.lastY;
        double dz = now.getZ() - tracked.lastZ;
        if (dx * dx + dy * dy + dz * dz < MIN_STRETCH_BLOCKS * MIN_STRETCH_BLOCKS) {
            return;
        }
        pipeline.submit(new ShotSegment(
                meta.attackerId(), world,
                tracked.lastX, tracked.lastY, tracked.lastZ,
                now.getX(), now.getY(), now.getZ(),
                tick, false, tracked.details));
        tracked.moveTo(now);
    }

    @Nullable
    ShotMeta getShotMeta(@NotNull UUID projectileId) {
        TrackedShot tracked = shotsByProjectile.get(projectileId);
        return tracked == null ? null : tracked.meta;
    }

    void consumeShotMeta(@NotNull UUID projectileId) {
        shotsByProjectile.remove(projectileId);
    }

    /** Projectiles currently tracked, for the counters command. */
    public int inFlight() {
        return shotsByProjectile.size();
    }

    static ItemStack resolveProjectileItemStack(@NotNull Projectile projectile) {
        if (projectile instanceof ThrowableProjectile throwableProjectile) {
            return throwableProjectile.getItem();
        } else if (projectile instanceof AbstractArrow abstractArrow) {
            return abstractArrow.getItemStack();
        } else {
            ItemStack item = projectile.getPickItemStack();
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
    ) {
    }

    /**
     * A shot, the projectile carrying it, and where that was last seen. Only the tick task and the
     * hit handler move it, both on the main thread. Holds the projectile itself rather than looking
     * it up by id every tick; an entry lives at most {@link #MAX_FLIGHT_TICKS}.
     */
    private static final class TrackedShot {
        final Projectile projectile;
        final ShotMeta meta;
        final ShotDetails details;
        final long launchedAtTick;
        UUID lastWorld;
        double lastX;
        double lastY;
        double lastZ;

        TrackedShot(Projectile projectile, ShotMeta meta, long launchedAtTick) {
            this.projectile = projectile;
            this.meta = meta;
            this.details = new ShotDetails(meta.weaponBytes(), meta.projectileBytes(), meta.yaw(), meta.pitch());
            this.launchedAtTick = launchedAtTick;
            moveTo(projectile.getLocation());
        }

        void moveTo(Location now) {
            this.lastWorld = now.getWorld() == null ? null : now.getWorld().getUID();
            this.lastX = now.getX();
            this.lastY = now.getY();
            this.lastZ = now.getZ();
        }
    }
}
