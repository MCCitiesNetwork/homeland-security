package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotVolley;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotVolleys;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrowableProjectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * The vanilla projectiles in flight, from launch to landing, so a hit can be recorded with the
 * weapon and angles it was fired with, and a miss can be judged on the path the projectile actually
 * flew. {@link ProjectileShotListener} tells it of each launch and landing.
 * <p>
 * An arrow's destination is not known when it leaves the bow and its target has a second or two
 * to move, so a miss is not judged once at the end: {@link #sampleInFlight} hands the intent
 * worker the stretch each arrow flew since last tick, and the worker tests every stretch against
 * where everyone stood at that moment. That is the corridor. The final stretch, to the block it
 * hit, goes on {@link #landed}. A projectile that never lands - despawned, removed, unloaded with
 * its chunk - is forgotten after {@link #MAX_FLIGHT_TICKS}.
 * <p>
 * Nothing here decides who the miss was aimed at, records anything, or reads fight state. Those
 * happen on the main thread in {@link ShotIntentTicker}, from what the worker hands back, and in
 * {@link FightRecorder}, which reads a hit's shot back from here.
 */
public final class ProjectileShots {

    /** Longer than any arrow flies. An entry older than this belongs to a projectile that never landed. */
    static final long MAX_FLIGHT_TICKS = 200L;

    /** A stretch shorter than this is a projectile at rest, not a flight worth judging. */
    private static final double MIN_STRETCH_BLOCKS = 0.05D;

    /** The shots in flight. A plain map: only the main thread touches it, through {@link #shots}. */
    private final @NotNull Map<UUID, TrackedShot> shotsByProjectile = new HashMap<>();
    private final @NotNull ShotVolleys volleys = new ShotVolleys();
    private final @NotNull ShotIntentPipeline pipeline;
    private final @NotNull BooleanSupplier onMainThread;

    /**
     * @param onMainThread whether the caller is on the main thread; the server's own answer in
     *                     production. Asked at every touch of the shots, which no other thread may make
     */
    public ProjectileShots(@NotNull ShotIntentPipeline pipeline, @NotNull BooleanSupplier onMainThread) {
        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        this.onMainThread = Objects.requireNonNull(onMainThread, "onMainThread");
    }

    /**
     * The shots in flight, for the main thread. A shot is paired with its hit by the current tick,
     * which only the main thread can read, so any other thread asking is a mistake, refused here
     * rather than read from a map that was never meant to be shared.
     */
    private @NotNull Map<UUID, TrackedShot> shots() {
        if (!onMainThread.getAsBoolean()) {
            throw new IllegalStateException("The shots in flight are read and written on the main thread only.");
        }
        return shotsByProjectile;
    }

    /**
     * A projectile has been fired, with what it was fired with. It is kept until it lands, is gone,
     * or has flown longer than {@link #MAX_FLIGHT_TICKS}.
     */
    void launched(@NotNull Projectile projectile, @NotNull ShotMeta meta) {
        // Nobody's shot is never judged as a miss, so it needs no volley to be judged with.
        ShotVolley volley = meta.attackerId().map(shooter -> volleys.fired(shooter, meta.firedTick())).orElseGet(ShotVolley::new);
        shots().put(projectile.getUniqueId(), new TrackedShot(projectile, meta, volley));
    }

    /**
     * A projectile has landed. One that landed on an entity is left for the recorder, which reads
     * its shot from the damage that follows. One that landed on a block has its last stretch judged,
     * and is then forgotten, unless it hurts after landing: a potion or a rocket is kept until the
     * next sweep, since its damage on this tick reads the shot back for what was thrown and from
     * where. Forgotten at once, a potion that burst on the floor told its target they were attacked
     * "using their  from 0.0 blocks away".
     *
     * @param projectile the projectile, read for where it is as it lands and for {@link #hurtsAfterLanding}
     * @param onEntity   the entity it landed on, or empty for a block
     */
    void landed(@NotNull Projectile projectile, @NotNull Optional<Entity> onEntity, long tick) {
        UUID projectileId = projectile.getUniqueId();
        TrackedShot tracked = notDeflected(projectileId).orElse(null);
        if (tracked == null) return;
        if (onEntity.isPresent()) {
            onEntity.flatMap(FightParticipants::sideOf)
                    .filter(side -> !tracked.meta.attackerId().equals(Optional.of(side)))
                    .ifPresent(tracked.details.volley()::touched);
            return;
        }

        submitStretch(tracked, projectile.getLocation(), tick);
        if (hurtsAfterLanding(projectile)) {
            return;
        }
        forget(projectileId);
    }

    /**
     * Main thread, once a tick. Hands the worker the stretch each projectile with a player behind it
     * flew since the last call, and forgets projectiles that are gone, have flown too long to still
     * be flying, or that somebody deflected.
     */
    void sampleInFlight(long tick) {
        Iterator<TrackedShot> flying = shots().values().iterator();
        while (flying.hasNext()) {
            TrackedShot tracked = flying.next();
            if (!tracked.projectile.isValid() || tick - tracked.meta.firedTick() > MAX_FLIGHT_TICKS || tracked.deflected()) {
                flying.remove();
                tracked.details.volley().ended();
                continue;
            }
            // Nobody to credit a miss to - a dispenser's arrow, a skeleton's. Kept only so a hit it
            // lands is recorded with what was fired, which needs no sampling.
            if (tracked.meta.attackerId().isEmpty()) continue;
            submitStretch(tracked, tracked.projectile.getLocation(), tick);
        }
    }

    private void submitStretch(@NotNull TrackedShot tracked, @NotNull Location now, long tick) {
        Optional<UUID> shooter = tracked.meta.attackerId();
        World inWorld = now.getWorld();
        if (shooter.isEmpty() || inWorld == null) {
            // Nobody to credit a miss to - a dispenser's arrow - or nowhere to judge it. Still
            // tracked, so a hit it lands is recorded with what was fired.
            tracked.moveTo(now);
            return;
        }
        shooter.ifPresent(shooterId -> submitStretch(tracked, now, inWorld.getUID(), tick, shooterId));
    }

    private void submitStretch(@NotNull TrackedShot tracked, @NotNull Location now, @NotNull UUID world, long tick,
                               @NotNull UUID shooterId) {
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
        LocationDto firedFrom = tracked.meta.origin();
        double flownX = tracked.lastX - firedFrom.x();
        double flownY = tracked.lastY - firedFrom.y();
        double flownZ = tracked.lastZ - firedFrom.z();
        pipeline.submit(new ShotSegment(
                shooterId, world,
                tracked.lastX, tracked.lastY, tracked.lastZ,
                now.getX(), now.getY(), now.getZ(),
                tick, false, Math.sqrt(flownX * flownX + flownY * flownY + flownZ * flownZ), tracked.details));
        tracked.moveTo(now);
    }

    /** The shot a projectile was fired with, or empty for one never tracked or since deflected. */
    @NotNull
    Optional<ShotMeta> getShotMeta(@NotNull UUID projectileId) {
        return notDeflected(projectileId).map(tracked -> tracked.meta);
    }

    /**
     * The shot a projectile carries, unless somebody deflected it since. A deflected shot is the
     * deflector's, so it is forgotten here, and every reader sees a projectile never tracked: its
     * flight back is no near miss of the archer's, and the archer's bow is no evidence against the
     * deflector.
     */
    private @NotNull Optional<TrackedShot> notDeflected(@NotNull UUID projectileId) {
        TrackedShot tracked = shots().get(projectileId);
        if (tracked == null) {
            return Optional.empty();
        }
        if (tracked.deflected()) {
            forget(projectileId);
            return Optional.empty();
        }
        return Optional.of(tracked);
    }

    /** Forgets a projectile's shot, once the hit it made has been recorded. */
    void consumeShotMeta(@NotNull UUID projectileId) {
        forget(projectileId);
    }

    private void forget(@NotNull UUID projectileId) {
        TrackedShot tracked = shots().remove(projectileId);
        if (tracked != null) tracked.details.volley().ended();
    }

    /** The entity that shot a projectile, or empty for a dispenser, or a shooter who has logged out. */
    static @NotNull Optional<Entity> shooterOf(@NotNull Projectile projectile) {
        return projectile.getShooter() instanceof Entity shooter ? Optional.of(shooter) : Optional.empty();
    }

    /**
     * Whether a projectile does its harm after it lands, and to everybody it reaches: a potion, a
     * rocket. Its shot is kept until the sweep finds it gone, where an arrow's is done with at its
     * hit. Asked by the listener and by the recorder, which must agree.
     */
    static boolean hurtsAfterLanding(@NotNull Projectile projectile) {
        return projectile instanceof ThrownPotion || projectile instanceof Firework;
    }

    /** The item the projectile is, or empty when the server reports none. */
    static @NotNull Optional<ItemStack> resolveProjectileItemStack(@NotNull Projectile projectile) {
        if (projectile instanceof ThrowableProjectile throwableProjectile) {
            return Optional.ofNullable(throwableProjectile.getItem());
        } else if (projectile instanceof AbstractArrow abstractArrow) {
            return Optional.ofNullable(abstractArrow.getItemStack());
        } else if (projectile instanceof Firework firework) {
            // A rocket has no item to pick up, so it is asked for the one it was made from.
            return Optional.of(firework.getItem());
        } else {
            ItemStack item = projectile.getPickItemStack();
            item.setAmount(1);
            return Optional.of(item);
        }
    }

    /**
     * @param attackerId who fired it, or empty when nobody a miss could be credited to did
     * @param answering  who answered for it as it was fired ({@code WhoAnswers.forAttacker} of the
     *                   shooter), for a hit that lands once the shooter has logged out
     * @param firedTick  when it was fired: the life of its shooter a hit it makes belongs to reads from
     *                   here, and the shot is forgotten {@link #MAX_FLIGHT_TICKS} after it
     */
    record ShotMeta(
            @NotNull Optional<UUID> attackerId,
            @NotNull Optional<UUID> answering,
            byte @NotNull [] weaponBytes,
            byte @NotNull [] projectileBytes,
            @NotNull LocationDto origin,
            float yaw,
            float pitch,
            long firedTick
    ) {
    }

    /**
     * A shot, the projectile carrying it, and where that was last seen. Only the tick task and the
     * landing move it, both on the main thread. Holds the projectile itself rather than looking it
     * up by id every tick; an entry lives at most {@link #MAX_FLIGHT_TICKS}.
     */
    private static final class TrackedShot {
        final @NotNull Projectile projectile;
        final @NotNull ShotMeta meta;
        final @NotNull ShotDetails details;
        @Nullable UUID lastWorld;
        double lastX;
        double lastY;
        double lastZ;

        TrackedShot(@NotNull Projectile projectile, @NotNull ShotMeta meta, @NotNull ShotVolley volley) {
            this.projectile = projectile;
            this.meta = meta;
            this.details = new ShotDetails(meta.weaponBytes(), meta.projectileBytes(), meta.yaw(), meta.pitch(), OptionalLong.of(meta.firedTick()),
                    volley);
            moveTo(projectile.getLocation());
        }

        /**
         * Whether the projectile now has another owner: somebody deflected it. The owner's id, unlike
         * the shooter, survives the archer logging out, so a logout is not read as a deflection.
         */
        boolean deflected() {
            // Paper sets the owner whenever the shooter is an entity, so no fallback to the shooter is needed.
            Optional<UUID> owner = Optional.ofNullable(projectile.getOwnerUniqueId());
            return meta.attackerId().isPresent() && owner.isPresent() && !owner.equals(meta.attackerId());
        }

        void moveTo(@NotNull Location now) {
            this.lastWorld = now.getWorld() == null ? null : now.getWorld().getUID();
            this.lastX = now.getX();
            this.lastY = now.getY();
            this.lastZ = now.getZ();
        }
    }
}
