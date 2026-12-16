package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * The vertical resolver, driven by a scripted probe, a hand-built config and no world: the lerp Y
 * snaps onto flat ground, a step up hops and settles, an edge becomes an accelerating fall that
 * lands exactly, a wall is held at until the recording climbs it, a fall outrunning the probe keeps
 * falling, and a reset forgets the fall. The one policy under test everywhere: a standing actor
 * never rides the lerp Y into the air.
 * <p>
 * Coordinates are deliberately distinct and away from zero, so a transposed argument cannot hide.
 */
class ActorVerticalMotionTest {

    private static final double X = 12.25D;
    private static final double Z = -7.75D;

    /**
     * The shipped tuning, handed over the same way production hands it over - as a supplier, since
     * a reload swaps the instance. Every number below is one of these values.
     */
    private static final Supplier<ReplayActorPhysicsSettings> PHYSICS = ActorPhysicsFixture::defaults;

    /** A probe answering whatever the test scripted, remembering how it was keyed. */
    private static final class ScriptedProbe implements ActorVerticalMotion.GroundProbe {

        private @NotNull OptionalDouble groundY = OptionalDouble.empty();
        private double lastFromY = Double.NaN;

        private void ground(double y) {
            groundY = OptionalDouble.of(y);
        }

        private void noGround() {
            groundY = OptionalDouble.empty();
        }

        @Override
        public @NotNull OptionalDouble groundYAt(double x, double fromY, double z) {
            lastFromY = fromY;
            return groundY;
        }
    }

    @Test
    void flatGroundSnapsTheLerpYOntoTheGround() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);

        // The lerp between keyframes floats the pose Y; the actor must stand on the ground anyway.
        Assertions.assertThat(motion.resolveY(X, 64.62D, Z, probe)).isCloseTo(64.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.resolveY(X, 64.91D, Z, probe)).isCloseTo(64.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void shallowDropSnapsDownWithoutFalling() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.2D, Z, probe);

        // A stair-scale drop is a step, not a fall: the actor walks down it in one tick.
        probe.ground(62.6D);
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isCloseTo(62.6D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void aTwoBlockDropIsAlreadyAFallNotASilentSnap() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.2D, Z, probe);

        // Beyond stair scale a silent snap reads as a vertical teleport; gravity must show.
        probe.ground(62.0D);
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isCloseTo(63.5D, Assertions.within(1.0E-9D)); // 0.5
        Assertions.assertThat(motion.isFalling()).isTrue();
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isCloseTo(62.4D, Assertions.within(1.0E-9D)); // 1.1
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isEqualTo(62.0D); // 1.7 shortened to land
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void stepUpHopsWithOvershootThenSettles() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.2D, Z, probe);

        // A full-block step up overshoots by the hop amount; the client draws the arc.
        probe.ground(65.0D);
        Assertions.assertThat(motion.resolveY(X, 64.5D, Z, probe)).isCloseTo(65.3D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();

        // The next tick's small snap down is the landing of the hop.
        Assertions.assertThat(motion.resolveY(X, 64.8D, Z, probe)).isCloseTo(65.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void fractionalGroundSnapsExactlyOntoTheSlabTop() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        // The probe answers real surface tops now: a bottom slab is 64.5, not 65.
        probe.ground(64.5D);

        Assertions.assertThat(motion.resolveY(X, 64.83D, Z, probe)).isCloseTo(64.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.resolveY(X, 64.97D, Z, probe)).isCloseTo(64.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void halfBlockStepUpIsAPlainStepNotAHop() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.2D, Z, probe);

        // A slab's half-block step is under vanilla's auto-step height: a recorded player glided
        // up it without jumping, so the render must not invent a hop. Plain snap onto 64.5.
        probe.ground(64.5D);
        Assertions.assertThat(motion.resolveY(X, 64.4D, Z, probe)).isCloseTo(64.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();

        // And stepping back off the slab is the same plain step down.
        probe.ground(64.0D);
        Assertions.assertThat(motion.resolveY(X, 64.6D, Z, probe)).isCloseTo(64.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void carpetSurfaceIsSnappedOntoExactly() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        // A carpeted floor's real surface: a sixteenth of a block proud of the cube below it.
        probe.ground(64.0625D);

        Assertions.assertThat(motion.resolveY(X, 64.4D, Z, probe)).isCloseTo(64.0625D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.resolveY(X, 64.2D, Z, probe)).isCloseTo(64.0625D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void stairHalvesAreWalkedBetweenAsPlainSteps() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        // The low half of a bottom stair is footing at 64.5, the high half at 65.0: walking
        // across it is two half-block steps, silent both ways, never a hop and never a fall.
        probe.ground(64.5D);
        Assertions.assertThat(motion.resolveY(X, 64.6D, Z, probe)).isCloseTo(64.5D, Assertions.within(1.0E-9D));

        probe.ground(65.0D);
        Assertions.assertThat(motion.resolveY(X, 64.8D, Z, probe)).isCloseTo(65.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();

        probe.ground(64.5D);
        Assertions.assertThat(motion.resolveY(X, 64.9D, Z, probe)).isCloseTo(64.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void aFenceTopIsHeldAtNotStoodInside() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);

        // A fence collides a block and a half up - past what a step reaches - so the actor holds
        // at its base like at any wall, and never rests at the fence's visible top of 65.0.
        probe.ground(65.5D);
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isEqualTo(64.0D);
        Assertions.assertThat(motion.resolveY(X, 64.9D, Z, probe)).isEqualTo(64.0D);
        Assertions.assertThat(motion.isFalling()).isFalse();

        // Once the recording itself has climbed, the actor stands on the real collision top.
        Assertions.assertThat(motion.resolveY(X, 65.2D, Z, probe)).isEqualTo(65.5D);
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void fallLandsExactlyOnFractionalGround() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);

        // The edge drops onto a slab six blocks down: the fall must land exactly on its 58.5
        // surface, not on the integer below or above it.
        probe.ground(58.5D);
        Assertions.assertThat(motion.resolveY(X, 64.0D, Z, probe)).isCloseTo(63.5D, Assertions.within(1.0E-9D)); // 0.5
        Assertions.assertThat(motion.resolveY(X, 63.0D, Z, probe)).isCloseTo(62.4D, Assertions.within(1.0E-9D)); // +0.6 -> 1.1
        Assertions.assertThat(motion.resolveY(X, 62.0D, Z, probe)).isCloseTo(60.7D, Assertions.within(1.0E-9D)); // 1.7
        Assertions.assertThat(motion.isFalling()).isTrue();

        Assertions.assertThat(motion.resolveY(X, 59.0D, Z, probe)).isEqualTo(58.5D); // 2.3 shortened to land
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void initialGroundedYSnapsOntoFractionalGround() {
        ScriptedProbe probe = new ScriptedProbe();

        // A spawn over a slab stands on the slab's surface, inside the ordinary step window.
        probe.ground(64.5D);
        Assertions.assertThat(new ActorVerticalMotion(PHYSICS).initialGroundedY(X, 64.9D, Z, probe)).isEqualTo(64.5D);
    }

    @Test
    void walkingOffAnEdgeFallsWithAccelerationAndLandsExactlyOnTheGround() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);

        // The ground drops six blocks: beyond the snap-down window, so a real fall begins.
        probe.ground(58.0D);
        Assertions.assertThat(motion.resolveY(X, 64.0D, Z, probe)).isCloseTo(63.5D, Assertions.within(1.0E-9D)); // 0.5
        Assertions.assertThat(motion.isFalling()).isTrue();
        Assertions.assertThat(motion.resolveY(X, 63.0D, Z, probe)).isCloseTo(62.4D, Assertions.within(1.0E-9D)); // +0.6 -> 1.1
        // The probe window follows the falling actor, not the lerp - or landing would misjudge.
        Assertions.assertThat(probe.lastFromY).isCloseTo(63.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.resolveY(X, 62.0D, Z, probe)).isCloseTo(60.7D, Assertions.within(1.0E-9D)); // 1.7
        Assertions.assertThat(motion.resolveY(X, 61.0D, Z, probe)).isCloseTo(58.4D, Assertions.within(1.0E-9D)); // 2.3
        Assertions.assertThat(motion.isFalling()).isTrue();

        // The last step is shortened to land exactly on the ground, never through it.
        Assertions.assertThat(motion.resolveY(X, 59.0D, Z, probe)).isEqualTo(58.0D);
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void noGroundMeansFallingNeverStandingOnAir() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.noGround();

        // A pose in the air over a column with no readable ground: the actor falls, it does not
        // walk clamped at the recorded height - and the rising lerp cannot lift it back either.
        Assertions.assertThat(motion.resolveY(X, 71.37D, Z, probe)).isCloseTo(70.87D, Assertions.within(1.0E-9D)); // 0.5
        Assertions.assertThat(motion.isFalling()).isTrue();
        Assertions.assertThat(motion.resolveY(X, 74.92D, Z, probe)).isCloseTo(69.77D, Assertions.within(1.0E-9D)); // 1.1
        Assertions.assertThat(motion.isFalling()).isTrue();
    }

    @Test
    void landingClampsUpwardOntoGroundThatAppearsMidFall() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.noGround();
        motion.resolveY(X, 71.0D, Z, probe); // 70.5, falling
        motion.resolveY(X, 71.0D, Z, probe); // 69.4

        // The chunk loads and its surface is ABOVE the fallen actor: landing clamps exactly onto
        // it, upward included - falling through merely-unloaded terrain must self-heal.
        probe.ground(70.0D);
        Assertions.assertThat(motion.resolveY(X, 71.0D, Z, probe)).isEqualTo(70.0D);
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void losingTheGroundMidFallKeepsFalling() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);
        probe.ground(58.0D);
        motion.resolveY(X, 64.0D, Z, probe); // 63.5, velocity 1.1
        Assertions.assertThat(motion.isFalling()).isTrue();

        // A pit deeper than the probe reads: the fall continues - snapping back up to the lerp Y
        // used to pop a falling actor into the air, the exact flight this class must forbid.
        probe.noGround();
        Assertions.assertThat(motion.resolveY(X, 70.5D, Z, probe)).isCloseTo(62.4D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isTrue();
        probe.ground(58.0D);
        Assertions.assertThat(motion.resolveY(X, 70.5D, Z, probe)).isCloseTo(60.7D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isTrue();
    }

    @Test
    void aWallIsHeldAtUntilTheRecordingClimbsIt() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);

        // The column ahead is a wall top, above what a step reaches. While the lerp Y is still
        // below it the actor holds at the base - following the lerp was how actors flew.
        probe.ground(65.5D);
        Assertions.assertThat(motion.resolveY(X, 64.3D, Z, probe)).isEqualTo(64.0D);
        Assertions.assertThat(motion.resolveY(X, 64.8D, Z, probe)).isEqualTo(64.0D);
        Assertions.assertThat(motion.isFalling()).isFalse();

        // Once the recording itself is at ledge height, the actor stands on the ledge - on the
        // ground, never on the lerp.
        Assertions.assertThat(motion.resolveY(X, 65.2D, Z, probe)).isEqualTo(65.5D);
        Assertions.assertThat(motion.isFalling()).isFalse();
    }

    @Test
    void resetForgetsTheFallAndRekeysAtTheNextPose() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);
        probe.ground(58.0D);
        motion.resolveY(X, 64.0D, Z, probe);
        Assertions.assertThat(motion.isFalling()).isTrue();

        // A teleport is a discontinuity: momentum must not survive it.
        motion.reset();
        probe.ground(20.0D);
        Assertions.assertThat(motion.resolveY(X, 20.44D, Z, probe)).isCloseTo(20.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.isFalling()).isFalse();
        // And the window keyed at the destination pose, not at the pre-teleport height.
        Assertions.assertThat(probe.lastFromY).isCloseTo(20.44D, Assertions.within(1.0E-9D));
    }

    @Test
    void resetToKeysTheWindowAtTheGivenYNotThePose() {
        ActorVerticalMotion motion = new ActorVerticalMotion(PHYSICS);
        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);

        motion.resetTo(30.0D);
        probe.ground(29.5D);
        Assertions.assertThat(motion.resolveY(X, 90.0D, Z, probe)).isCloseTo(29.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(probe.lastFromY).isEqualTo(30.0D);
    }

    @Test
    void initialGroundedYSnapsOnlyWithinTheStepWindow() {
        ScriptedProbe probe = new ScriptedProbe();

        probe.ground(64.0D);
        Assertions.assertThat(new ActorVerticalMotion(PHYSICS).initialGroundedY(X, 64.8D, Z, probe)).isEqualTo(64.0D);

        // Ground below the snap-down window: a spawn must not be yanked down a cliff.
        probe.ground(59.5D);
        Assertions.assertThat(new ActorVerticalMotion(PHYSICS).initialGroundedY(X, 64.2D, Z, probe)).isEqualTo(64.2D);

        // Ground above what a step can reach: trust the recorded height.
        probe.ground(66.0D);
        Assertions.assertThat(new ActorVerticalMotion(PHYSICS).initialGroundedY(X, 64.4D, Z, probe)).isEqualTo(64.4D);

        probe.noGround();
        Assertions.assertThat(new ActorVerticalMotion(PHYSICS).initialGroundedY(X, 64.6D, Z, probe)).isEqualTo(64.6D);
    }

    @Test
    void strongerConfiguredGravityFallsFaster() {
        // The point of the config is that the numbers still decide: doubling the acceleration must
        // make the same drop deepen faster, or the dials are decoration.
        ActorVerticalMotion shipped = new ActorVerticalMotion(PHYSICS);
        ActorVerticalMotion heavy = new ActorVerticalMotion(() -> ActorPhysicsFixture.tuned(
                ActorPhysicsFixture.FALL_ACCELERATION_BLOCKS_PER_TICK * 2.0D,
                ActorPhysicsFixture.MOVING_EPSILON_BLOCKS_PER_TICK,
                ActorPhysicsFixture.FALLING_PITCH_DEGREES));

        ScriptedProbe shippedProbe = new ScriptedProbe();
        ScriptedProbe heavyProbe = new ScriptedProbe();
        shippedProbe.ground(64.0D);
        heavyProbe.ground(64.0D);
        shipped.resolveY(X, 64.1D, Z, shippedProbe);
        heavy.resolveY(X, 64.1D, Z, heavyProbe);

        // The floor is far below, so nothing lands and shortens a step.
        shippedProbe.ground(50.0D);
        heavyProbe.ground(50.0D);

        // The first tick falls at the initial speed either way - acceleration has not applied yet.
        Assertions.assertThat(shipped.resolveY(X, 64.0D, Z, shippedProbe)).isCloseTo(63.5D, Assertions.within(1.0E-9D));
        Assertions.assertThat(heavy.resolveY(X, 64.0D, Z, heavyProbe)).isCloseTo(63.5D, Assertions.within(1.0E-9D));

        // The second is where the dial shows: 0.5 + 0.6 against 0.5 + 1.2.
        Assertions.assertThat(shipped.resolveY(X, 63.0D, Z, shippedProbe)).isCloseTo(62.4D, Assertions.within(1.0E-9D));
        Assertions.assertThat(heavy.resolveY(X, 63.0D, Z, heavyProbe)).isCloseTo(61.8D, Assertions.within(1.0E-9D));
    }

    @Test
    void aReloadedGravityTakesEffectOnALivingActor() {
        // Why the config is a supplier and never a captured value: /hs reload swaps the instance,
        // and an actor built before the reload must fall by the new number, not the old one.
        ReplayActorPhysicsSettings[] current = {ActorPhysicsFixture.defaults()};
        ActorVerticalMotion motion = new ActorVerticalMotion(() -> current[0]);

        ScriptedProbe probe = new ScriptedProbe();
        probe.ground(64.0D);
        motion.resolveY(X, 64.1D, Z, probe);
        probe.ground(50.0D);
        Assertions.assertThat(motion.resolveY(X, 64.0D, Z, probe)).isCloseTo(63.5D, Assertions.within(1.0E-9D)); // 0.5, velocity 1.1

        current[0] = ActorPhysicsFixture.tuned(
                ActorPhysicsFixture.FALL_ACCELERATION_BLOCKS_PER_TICK * 2.0D,
                ActorPhysicsFixture.MOVING_EPSILON_BLOCKS_PER_TICK,
                ActorPhysicsFixture.FALLING_PITCH_DEGREES);

        // This tick still moves by the velocity the old gravity built, then accelerates by the new
        // one: 63.5 - 1.1, with the velocity going to 1.1 + 1.2 rather than 1.1 + 0.6.
        Assertions.assertThat(motion.resolveY(X, 63.0D, Z, probe)).isCloseTo(62.4D, Assertions.within(1.0E-9D));
        Assertions.assertThat(motion.resolveY(X, 62.0D, Z, probe)).isCloseTo(60.1D, Assertions.within(1.0E-9D));
    }
}
