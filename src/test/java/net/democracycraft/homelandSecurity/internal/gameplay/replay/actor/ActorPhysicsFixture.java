package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayActorPhysicsConfig;

/**
 * The actor physics at the values they shipped as compiled-in constants, built through the
 * production config's own positional constructor.
 * <p>
 * Every assertion in the actor tests was written against those numbers, so they are stated here
 * once: a test that says a two-block drop is already a fall is really saying it against a
 * 1.6-block snap-down window, and it must keep saying that after the window became a config key
 * an admin can move.
 */
final class ActorPhysicsFixture {

    static final double MAX_STEP_UP_BLOCKS = 1.25D;
    static final double MAX_SNAP_DOWN_BLOCKS = 1.6D;
    static final double CLIMB_ARRIVAL_SLACK_BLOCKS = 0.5D;
    static final double HOP_THRESHOLD_BLOCKS = 0.6D;
    static final double HOP_OVERSHOOT_BLOCKS = 0.3D;
    static final double FALL_INITIAL_BLOCKS_PER_TICK = 0.5D;
    static final double FALL_ACCELERATION_BLOCKS_PER_TICK = 0.6D;
    static final double FALL_TERMINAL_BLOCKS_PER_TICK = 6.0D;
    static final double MAX_WALL_CLIMB_BLOCKS = 2.5D;
    static final double TELEPORT_SNAP_DISTANCE_BLOCKS = 7.5D;
    static final double MIDPOINT_CHECK_STEP_BLOCKS = 0.9D;
    static final double ROUTE_MIN_DISTANCE_BLOCKS = 0.8D;
    static final double GROUND_PROBE_SCAN_ABOVE_BLOCKS = 1.5D;
    static final int GROUND_PROBE_SCAN_DEPTH_BLOCKS = 48;
    static final double STANDING_ROOM_HEIGHT_BLOCKS = 1.8D;
    static final int SURFACE_SCAN_UP_BLOCKS = 12;
    static final double EYE_HEIGHT_BLOCKS = 1.62D;
    static final double MAX_PROJECTILE_VELOCITY_BLOCKS_PER_TICK = 3.9D;
    static final double MOVING_EPSILON_BLOCKS_PER_TICK = 0.05D;
    static final double FALLING_PITCH_DEGREES = 30.0D;

    private ActorPhysicsFixture() {
    }

    /** The shipped tuning. */
    static ReplayActorPhysicsConfig defaults() {
        return tuned(FALL_ACCELERATION_BLOCKS_PER_TICK, MOVING_EPSILON_BLOCKS_PER_TICK, FALLING_PITCH_DEGREES);
    }

    /**
     * The shipped tuning with the three dials a test moves given explicitly, so a test can prove a
     * changed value actually changes what an actor does.
     */
    static ReplayActorPhysicsConfig tuned(
            double fallAccelerationBlocksPerTick,
            double movingEpsilonBlocksPerTick,
            double fallingPitchDegrees
    ) {
        return new ReplayActorPhysicsConfig(
                MAX_STEP_UP_BLOCKS,
                MAX_SNAP_DOWN_BLOCKS,
                CLIMB_ARRIVAL_SLACK_BLOCKS,
                HOP_THRESHOLD_BLOCKS,
                HOP_OVERSHOOT_BLOCKS,
                FALL_INITIAL_BLOCKS_PER_TICK,
                fallAccelerationBlocksPerTick,
                FALL_TERMINAL_BLOCKS_PER_TICK,
                MAX_WALL_CLIMB_BLOCKS,
                TELEPORT_SNAP_DISTANCE_BLOCKS,
                MIDPOINT_CHECK_STEP_BLOCKS,
                ROUTE_MIN_DISTANCE_BLOCKS,
                GROUND_PROBE_SCAN_ABOVE_BLOCKS,
                GROUND_PROBE_SCAN_DEPTH_BLOCKS,
                STANDING_ROOM_HEIGHT_BLOCKS,
                SURFACE_SCAN_UP_BLOCKS,
                EYE_HEIGHT_BLOCKS,
                MAX_PROJECTILE_VELOCITY_BLOCKS_PER_TICK,
                movingEpsilonBlocksPerTick,
                fallingPitchDegrees
        );
    }
}
