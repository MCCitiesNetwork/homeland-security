package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import org.junit.jupiter.api.Test;

/**
 * The facing priority as pure math: authored beats travel, travel beats the recorded idle look,
 * and the travel yaw follows Minecraft's convention (0 south, 90 west). In reverse the travel
 * look flips, so a rewound actor keeps facing where it was originally going.
 */
class ReplayFacingResolverTest {

    private static final float IDLE_YAW_DEGREES = 123.4F;
    private static final float IDLE_PITCH_DEGREES = -12.5F;

    /** The shipped tuning: the jitter epsilon and the falling tilt these assertions were written against. */
    private static final ReplayActorPhysicsSettings PHYSICS = ActorPhysicsFixture.defaults();

    @Test
    void travelYawFollowsTheMinecraftConvention() {
        Assertions.assertThat(ReplayFacingResolver.travelYawDegrees(0.0D, 2.0D)).isCloseTo(0.0F, Assertions.within(1.0E-4F));     // south
        Assertions.assertThat(ReplayFacingResolver.travelYawDegrees(-2.0D, 0.0D)).isCloseTo(90.0F, Assertions.within(1.0E-4F));   // west
        Assertions.assertThat(ReplayFacingResolver.travelYawDegrees(2.0D, 0.0D)).isCloseTo(-90.0F, Assertions.within(1.0E-4F));   // east
        Assertions.assertThat(Math.abs(ReplayFacingResolver.travelYawDegrees(0.0D, -2.0D)))
                .isCloseTo(180.0F, Assertions.within(1.0E-4F));                                                        // north
        Assertions.assertThat(ReplayFacingResolver.travelYawDegrees(1.0D, 1.0D)).isCloseTo(-45.0F, Assertions.within(1.0E-4F));   // south-east
    }

    @Test
    void movingActorFacesItsTravelNotTheRecordedLook() {
        ReplayFacing facing = ReplayFacingResolver.resolve(PHYSICS,
                -1.5D, 0.0D, false, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(facing.yawDegrees()).isCloseTo(90.0F, Assertions.within(1.0E-4F));
        Assertions.assertThat(facing.pitchDegrees()).isEqualTo(ReplayFacingResolver.LEVEL_PITCH_DEGREES);
    }

    @Test
    void reversedTravelFacesWhereTheActorWasOriginallyGoing() {
        // In reverse the same westward step is a rewind of an eastward walk: the actor must keep
        // the eastward look and back out, not turn around and appear to walk the other way.
        ReplayFacing forward = ReplayFacingResolver.resolve(PHYSICS,
                -1.5D, 0.0D, false, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);
        ReplayFacing reversed = ReplayFacingResolver.resolve(PHYSICS,
                -1.5D, 0.0D, false, PlaybackDirection.REVERSE, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(forward.yawDegrees()).isCloseTo(90.0F, Assertions.within(1.0E-4F));
        Assertions.assertThat(reversed.yawDegrees()).isCloseTo(-90.0F, Assertions.within(1.0E-4F));
    }

    @Test
    void reversedJitterStillHoldsTheIdleLook() {
        // The negation must not disturb the magnitude, so the moving epsilon reads identically.
        ReplayFacing facing = ReplayFacingResolver.resolve(PHYSICS,
                0.03D, 0.02D, false, PlaybackDirection.REVERSE, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(facing.yawDegrees()).isEqualTo(IDLE_YAW_DEGREES);
        Assertions.assertThat(facing.pitchDegrees()).isEqualTo(IDLE_PITCH_DEGREES);
    }

    @Test
    void belowTheEpsilonTheRecordedIdleLookHolds() {
        // Interpolation jitter between near-identical keyframes must not steer the head.
        ReplayFacing facing = ReplayFacingResolver.resolve(PHYSICS,
                0.03D, 0.02D, false, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(facing.yawDegrees()).isEqualTo(IDLE_YAW_DEGREES);
        Assertions.assertThat(facing.pitchDegrees()).isEqualTo(IDLE_PITCH_DEGREES);
    }

    @Test
    void authoredFacingWinsOverTravel() {
        // Near an effect keyframe the recorded look faces the victim by construction - in either
        // playback direction.
        ReplayFacing authored = new ReplayFacing(37.5F, -8.25F);

        ReplayFacing forward = ReplayFacingResolver.resolve(PHYSICS,
                authored, 0.0D, 5.0D, false, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);
        ReplayFacing reversed = ReplayFacingResolver.resolve(PHYSICS,
                authored, 0.0D, 5.0D, false, PlaybackDirection.REVERSE, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(forward).isEqualTo(authored);
        Assertions.assertThat(reversed).isEqualTo(authored);
    }

    @Test
    void fallingTiltsTheTravelLookDown() {
        ReplayFacing falling = ReplayFacingResolver.resolve(PHYSICS,
                0.0D, 2.0D, true, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);
        ReplayFacing level = ReplayFacingResolver.resolve(PHYSICS,
                0.0D, 2.0D, false, PlaybackDirection.FORWARD, IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(falling.pitchDegrees()).isEqualTo(PHYSICS.fallingPitchDegrees());
        Assertions.assertThat(level.pitchDegrees()).isEqualTo(ReplayFacingResolver.LEVEL_PITCH_DEGREES);
        // The heading itself is unchanged by the fall.
        Assertions.assertThat(falling.yawDegrees()).isEqualTo(level.yawDegrees());
    }

    @Test
    void aWiderConfiguredEpsilonReadsTheSameStepAsJitter() {
        // The dials must actually decide. A step of about 0.36 blocks steers the look under the
        // shipped epsilon and is jitter under a wider one - same step, different configured answer.
        ReplayActorPhysicsSettings wideEpsilon = ActorPhysicsFixture.tuned(
                ActorPhysicsFixture.FALL_ACCELERATION_BLOCKS_PER_TICK,
                0.5D,
                ActorPhysicsFixture.FALLING_PITCH_DEGREES);

        ReplayFacing steered = ReplayFacingResolver.resolve(
                PHYSICS, -0.3D, 0.2D, false, PlaybackDirection.FORWARD,
                IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);
        ReplayFacing held = ReplayFacingResolver.resolve(
                wideEpsilon, -0.3D, 0.2D, false, PlaybackDirection.FORWARD,
                IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(steered.yawDegrees()).isNotEqualTo(IDLE_YAW_DEGREES);
        Assertions.assertThat(held.yawDegrees()).isEqualTo(IDLE_YAW_DEGREES);
        Assertions.assertThat(held.pitchDegrees()).isEqualTo(IDLE_PITCH_DEGREES);
    }

    @Test
    void theConfiguredFallingTiltIsWhatAFallingActorLooksDownBy() {
        ReplayActorPhysicsSettings steepTilt = ActorPhysicsFixture.tuned(
                ActorPhysicsFixture.FALL_ACCELERATION_BLOCKS_PER_TICK,
                ActorPhysicsFixture.MOVING_EPSILON_BLOCKS_PER_TICK,
                75.5D);

        ReplayFacing falling = ReplayFacingResolver.resolve(
                steepTilt, 0.0D, 2.0D, true, PlaybackDirection.FORWARD,
                IDLE_YAW_DEGREES, IDLE_PITCH_DEGREES);

        Assertions.assertThat(falling.pitchDegrees()).isEqualTo(75.5F);
    }
}
