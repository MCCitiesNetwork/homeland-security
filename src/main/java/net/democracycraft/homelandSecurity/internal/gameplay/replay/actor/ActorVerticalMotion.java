package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayActorPhysicsConfig;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * Resolves where a replay actor's feet belong vertically, one render tick at a time.
 * <p>
 * Timeline poses are straight lerps between keyframes, so their Y floats along the line - an actor
 * walking down a hill would visibly fly. This class replaces the lerp Y with an honest one: stand
 * on the ground the probe finds, hop small steps up, fall when the ground drops away, hold at the
 * base of a wall the recording has not climbed yet, and fall when the probe reads no ground at
 * all. An actor is on the ground or falling towards it, never standing on air - that is the one
 * policy the whole class exists to enforce. Falling on an unreadable column self-heals: landing
 * clamps exactly onto whatever ground appears, upward included, so terrain that was merely
 * unloaded pulls the actor back to its surface.
 * <p>
 * Pure by construction: the world is reached only through the injected {@link GroundProbe} and
 * every number it decides by through the injected config, so unit tests drive this with a scripted
 * probe, a hand-built config and no server. The per-actor mutable state - the currently rendered Y
 * the probe window keys on, and the falling velocity - lives here, and must be {@link #reset()}
 * whenever the actor teleports or respawns, because a discontinuity must not carry falling
 * momentum or a stale ground window across the jump.
 * <p>
 * All velocities are per <em>render</em> tick, tuned for the replay's ~100ms cadence (two game
 * ticks per render tick), not per game tick.
 */
public final class ActorVerticalMotion {

    /**
     * Answers where the highest standable feet position is in the column at (x, z), scanning from
     * the configured reach above {@code fromY} downward - far enough up to catch the step the actor
     * is walking onto, low enough not to mistake a roof overhead for footing. The answer is the
     * footing's real top surface, so it is fractional over a slab or farmland ({@code 64.5}, not
     * {@code 65}). Empty when the scan finds nothing the implementation is willing to vouch for
     * (void below, or a column it cannot honestly read).
     */
    @FunctionalInterface
    public interface GroundProbe {
        @NotNull OptionalDouble groundYAt(double x, double fromY, double z);
    }

    /**
     * Every number this class decides by - the step window, the hop, the fall curve - lives in the
     * config, and it is held as a supplier rather than a value because {@code /hs reload} swaps the
     * instance: a captured one would keep an actor falling by yesterday's gravity for good.
     */
    private final @NotNull Supplier<ReplayActorPhysicsConfig> physicsConfig;

    /** Whether {@link #currentY} means anything yet; false until the first resolve after a reset. */
    private boolean keyed;

    /** The Y the actor is currently rendered at - the probe window keys on this, not on the lerp Y. */
    private double currentY;

    /** Zero when grounded or airborne-by-recording; positive exactly while a fall is playing out. */
    private double fallVelocityBlocksPerTick;

    public ActorVerticalMotion(@NotNull Supplier<ReplayActorPhysicsConfig> physicsConfig) {
        this.physicsConfig = physicsConfig;
    }

    /**
     * Resolves the Y to render this tick for the given interpolated pose position. Advances the
     * internal state; call exactly once per render tick per actor.
     */
    public double resolveY(double poseX, double poseY, double poseZ, @NotNull GroundProbe probe) {
        // Read once per tick: a reload landing mid-resolution must not judge the step by one rule
        // set and the fall it turns into by another.
        ReplayActorPhysicsConfig physics = physicsConfig.get();

        if (!keyed) {
            // First tick after a reset: the only honest window key is the pose itself.
            currentY = poseY;
            keyed = true;
        }

        OptionalDouble probedGround = probe.groundYAt(poseX, currentY, poseZ);
        if (probedGround.isEmpty()) {
            // No ground the probe can read: the actor falls. Holding the Y here was the last way
            // an actor could stand on air, and falling self-heals even against a chunk that was
            // merely unloaded - the moment ground becomes readable, landing clamps exactly onto
            // it, upward included.
            if (fallVelocityBlocksPerTick <= 0.0D) {
                fallVelocityBlocksPerTick = physics.fallInitialBlocksPerTick();
            }
            return continueFall(Double.NEGATIVE_INFINITY, physics);
        }

        double groundY = probedGround.getAsDouble();

        if (fallVelocityBlocksPerTick > 0.0D) {
            // Mid-fall: physics owns the Y until landing. Checked before the step window, or the
            // final ticks of a fall would snap the rest of the way down instead of falling it.
            return continueFall(groundY, physics);
        }

        double step = groundY - currentY;
        if (step > physics.maxStepUpBlocks()) {
            // The ground is above what a step can reach - the column is a wall or a ledge. The
            // actor climbs onto it only once the recording itself is up there; until then it
            // holds at the base. Following the floating lerp here was how actors flew over walls.
            if (poseY >= groundY - physics.climbArrivalSlackBlocks()) {
                currentY = groundY;
            }
            return currentY;
        }
        if (step < -physics.maxSnapDownBlocks()) {
            fallVelocityBlocksPerTick = physics.fallInitialBlocksPerTick();
            return continueFall(groundY, physics);
        }
        if (step >= physics.hopThresholdBlocks()) {
            // Overshoot now; next tick's step is a small snap down, which settles the hop.
            currentY = groundY + physics.hopOvershootBlocks();
            return currentY;
        }
        currentY = groundY;
        return currentY;
    }

    /** Whether a fall is currently playing out - the facing tilts down while this is true. */
    public boolean isFalling() {
        return fallVelocityBlocksPerTick > 0.0D;
    }

    /** Forgets everything; the next resolve keys the window at that tick's pose Y. */
    public void reset() {
        keyed = false;
        fallVelocityBlocksPerTick = 0.0D;
    }

    /** Re-keys at a known rendered Y - the destination of a teleport - with falling cleared. */
    public void resetTo(double y) {
        keyed = true;
        currentY = y;
        fallVelocityBlocksPerTick = 0.0D;
    }

    /**
     * The grounded Y for a one-off placement - a spawn, a corpse - keyed at the pose itself: snap
     * into the step window if the probe finds ground there, otherwise trust the pose.
     * <p>
     * An instance method only because the step window is configured, not compiled in; it reads and
     * writes none of the per-tick state, so calling it mid-playback cannot disturb a fall.
     */
    public double initialGroundedY(double x, double poseY, double z, @NotNull GroundProbe probe) {
        OptionalDouble probedGround = probe.groundYAt(x, poseY, z);
        if (probedGround.isEmpty()) {
            return poseY;
        }
        ReplayActorPhysicsConfig physics = physicsConfig.get();
        double step = probedGround.getAsDouble() - poseY;
        if (step > physics.maxStepUpBlocks() || step < -physics.maxSnapDownBlocks()) {
            return poseY;
        }
        return probedGround.getAsDouble();
    }

    private double continueFall(double groundY, @NotNull ReplayActorPhysicsConfig physics) {
        double nextY = currentY - fallVelocityBlocksPerTick;
        if (nextY <= groundY) {
            // Land exactly on the ground, never through it - the last step is shortened to fit.
            currentY = groundY;
            fallVelocityBlocksPerTick = 0.0D;
        } else {
            currentY = nextY;
            fallVelocityBlocksPerTick = Math.min(
                    fallVelocityBlocksPerTick + physics.fallAccelerationBlocksPerTick(),
                    physics.getFallTerminalBlocksPerTick()
            );
        }
        return currentY;
    }
}
