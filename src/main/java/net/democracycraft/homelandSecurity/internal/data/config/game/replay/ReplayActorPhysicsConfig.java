package net.democracycraft.homelandSecurity.internal.data.config.game.replay;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * How a replay actor's body behaves in the world: gravity, steps and hops, what it may climb, when
 * it refuses to walk into a block, where it looks, and how far it probes to answer any of that.
 * <p>
 * These were compile-time constants scattered across the actor classes. They are the difference
 * between an actor that reads like a player and one that skates, floats or clips, and that is
 * exactly the kind of thing a server tunes against its own map - so they live here, reloadable,
 * rather than in a rebuild.
 * <p>
 * Every distance is in blocks and every speed is per <em>render</em> tick, which is the replay's
 * own cadence, not the server's.
 */
@ConfigSerializable
public record ReplayActorPhysicsConfig(
        @Setting("max-step-up-blocks") double maxStepUpBlocks,
        @Setting("max-snap-down-blocks") double maxSnapDownBlocks,
        @Setting("climb-arrival-slack-blocks") double climbArrivalSlackBlocks,
        @Setting("hop-threshold-blocks") double hopThresholdBlocks,
        @Setting("hop-overshoot-blocks") double hopOvershootBlocks,
        @Setting("fall-initial-blocks-per-tick") double fallInitialBlocksPerTick,
        @Setting("fall-acceleration-blocks-per-tick") double fallAccelerationBlocksPerTick,
        @Setting("fall-terminal-blocks-per-tick") double fallTerminalBlocksPerTick,
        @Setting("max-wall-climb-blocks") double maxWallClimbBlocks,
        @Setting("teleport-snap-distance-blocks") double teleportSnapDistanceBlocks,
        @Setting("midpoint-check-step-blocks") double midpointCheckStepBlocks,
        @Setting("route-min-distance-blocks") double routeMinDistanceBlocks,
        @Setting("ground-probe-scan-above-blocks") double groundProbeScanAboveBlocks,
        @Setting("ground-probe-scan-depth-blocks") int groundProbeScanDepthBlocks,
        @Setting("standing-room-height-blocks") double standingRoomHeightBlocks,
        @Setting("surface-scan-up-blocks") int surfaceScanUpBlocks,
        @Setting("eye-height-blocks") double eyeHeightBlocks,
        @Setting("max-projectile-velocity-blocks-per-tick") double maxProjectileVelocityBlocksPerTick,
        @Setting("moving-epsilon-blocks-per-tick") double movingEpsilonBlocksPerTick,
        @Setting("falling-pitch-degrees") double fallingPitchDegrees
) {

    public ReplayActorPhysicsConfig {
        maxStepUpBlocks = maxStepUpBlocks > 0 ? maxStepUpBlocks : 1.25D;
        maxSnapDownBlocks = maxSnapDownBlocks > 0 ? maxSnapDownBlocks : 1.6D;
        climbArrivalSlackBlocks = climbArrivalSlackBlocks >= 0 ? climbArrivalSlackBlocks : 0.5D;
        hopThresholdBlocks = hopThresholdBlocks > 0 ? hopThresholdBlocks : 0.6D;
        hopOvershootBlocks = hopOvershootBlocks >= 0 ? hopOvershootBlocks : 0.3D;
        fallInitialBlocksPerTick = fallInitialBlocksPerTick > 0 ? fallInitialBlocksPerTick : 0.5D;
        fallAccelerationBlocksPerTick = fallAccelerationBlocksPerTick > 0 ? fallAccelerationBlocksPerTick : 0.6D;
        maxWallClimbBlocks = maxWallClimbBlocks >= 0 ? maxWallClimbBlocks : 2.5D;
        teleportSnapDistanceBlocks = teleportSnapDistanceBlocks > 0 ? teleportSnapDistanceBlocks : 7.5D;
        midpointCheckStepBlocks = midpointCheckStepBlocks > 0 ? midpointCheckStepBlocks : 0.9D;
        routeMinDistanceBlocks = routeMinDistanceBlocks > 0 ? routeMinDistanceBlocks : 0.8D;
        groundProbeScanAboveBlocks = groundProbeScanAboveBlocks > 0 ? groundProbeScanAboveBlocks : 1.5D;
        groundProbeScanDepthBlocks = groundProbeScanDepthBlocks > 0 ? groundProbeScanDepthBlocks : 48;
        standingRoomHeightBlocks = standingRoomHeightBlocks > 0 ? standingRoomHeightBlocks : 1.8D;
        surfaceScanUpBlocks = surfaceScanUpBlocks >= 0 ? surfaceScanUpBlocks : 12;
        eyeHeightBlocks = eyeHeightBlocks > 0 ? eyeHeightBlocks : 1.62D;
        maxProjectileVelocityBlocksPerTick = maxProjectileVelocityBlocksPerTick > 0 ? maxProjectileVelocityBlocksPerTick : 3.9D;
        movingEpsilonBlocksPerTick = movingEpsilonBlocksPerTick > 0 ? movingEpsilonBlocksPerTick : 0.05D;
    }

    /** Never below the initial speed: a terminal under it would decelerate a falling body. */
    public double getFallTerminalBlocksPerTick() {
        double terminal = fallTerminalBlocksPerTick > 0 ? fallTerminalBlocksPerTick : 6.0D;
        return Math.max(fallInitialBlocksPerTick(), terminal);
    }

    public float getFallingPitchDegrees() {
        return (float) fallingPitchDegrees;
    }
}
