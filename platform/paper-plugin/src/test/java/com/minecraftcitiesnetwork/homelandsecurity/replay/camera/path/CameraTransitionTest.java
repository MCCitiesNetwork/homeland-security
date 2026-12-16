package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraFrame;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayTimelineImp;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * The one promise the user spelled out twice: a focus handoff glides, it never snaps. Attacker A's
 * shot and attacker B's shot stand on different sides of the victim, and the whole pipeline -
 * composed shots through the sight pass through the built path - must carry the camera between
 * them at a bounded speed and a bounded turn rate, at every instant a viewer could scrub to.
 */
class CameraTransitionTest {

    private static final UUID VICTIM = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID ATTACKER_A = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");
    private static final UUID ATTACKER_B = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");
    private static final UUID WORLD = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");

    private static final double TURN_RATE_DEGREES_PER_SECOND = 120.0D;
    private static final long DENSE_STEP_MS = 25L;

    /**
     * Everyone stands still so every movement in the answer is the transition's own: A north of
     * the victim swings at 4000, B east of the victim swings at 12000, the victim falls at 16000.
     * The A shot has the camera due south at (20, 65.8, 14); the B shot due west at (14, 65.8,
     * 20) - about 8.5 blocks apart, which un-blended would be one giant snap at 4000.
     */
    private static ReplayTimeline twoAttackerFight() {
        ReplayActorTrackImp victim = new ReplayActorTrackImp(VICTIM, List.of(
                keyframe(0L, 20.0D, 64.0D, 20.0D, Set.of()),
                keyframe(16_000L, 20.0D, 64.0D, 20.0D, Set.of(ReplayKeyframeEffect.DEATH))));
        ReplayActorTrackImp attackerA = new ReplayActorTrackImp(ATTACKER_A, List.of(
                keyframe(4_000L, 20.0D, 64.0D, 30.0D, Set.of(ReplayKeyframeEffect.SWING))));
        ReplayActorTrackImp attackerB = new ReplayActorTrackImp(ATTACKER_B, List.of(
                keyframe(12_000L, 30.0D, 64.0D, 20.0D, Set.of(ReplayKeyframeEffect.SWING))));
        return new ReplayTimelineImp(16_000L, WORLD, List.of(victim, attackerA, attackerB));
    }

    private static ReplayKeyframeImp keyframe(long timeMs, double x, double y, double z, Set<ReplayKeyframeEffect> effects) {
        return new ReplayKeyframeImp(timeMs, x, y, z, 0.0f, 0.0f, new byte[0], false, effects);
    }

    /** A wide-open stage, so the sight pass keeps every composed shot exactly where it stood. */
    private static CameraCellGrid openStage() {
        String row = ".".repeat(45);
        List<String> rows = new ArrayList<>();
        for (int z = 0; z < 45; z++) {
            rows.add(row);
        }
        return new CameraCellGrid(rows.toArray(String[]::new));
    }

    private static CameraPathImp plannedPath() {
        ReplayTimeline timeline = twoAttackerFight();
        CameraPathSettings config = new CameraDials()
                .frameIntervalMillis(250)
                .transitionSeconds(1.5D)
                .maxTurnRateDegreesPerSecond(TURN_RATE_DEGREES_PER_SECOND)
                .build();
        List<CameraSample> composed = CameraShotList.compose(
                timeline, timeline.getTrack(VICTIM).orElseThrow(), 16_000L, config);
        List<CameraSample> sighted = CameraSightAdjuster.adjust(
                composed, timeline.getTrack(VICTIM).orElseThrow(), openStage(), config);
        List<CameraFrame> frames = new ArrayList<>();
        for (CameraSample sample : sighted) {
            frames.add(CameraFrameImp.describing(sample, Mockito.mock(World.class)));
        }
        return new CameraPathImp(frames, 0.25D, TURN_RATE_DEGREES_PER_SECOND);
    }

    @Test
    @DisplayName("the A-to-B handoff moves the camera gradually, never in a jump")
    void handoffInterpolatesPosition() {
        CameraPathImp path = plannedPath();

        // Dense sampling across the whole handoff window and its shoulders. The two shots stand
        // 8.49 blocks apart; a snap would show up as one step of that size, while the authored
        // glide spread over 1.5 seconds peaks near 0.21 blocks per 25 ms. The bound sits between
        // the two with room for the spline's rounding.
        double largestStep = 0.0D;
        CameraPose previous = path.poseAt(3_000L);
        for (long timeMs = 3_000L + DENSE_STEP_MS; timeMs <= 7_000L; timeMs += DENSE_STEP_MS) {
            CameraPose current = path.poseAt(timeMs);
            largestStep = Math.max(largestStep, distance(previous, current));
            previous = current;
        }
        Assertions.assertThat(largestStep).isLessThan(0.4D);
    }

    @Test
    @DisplayName("the pan across the handoff never exceeds the configured turn rate")
    void handoffPansWithinTheTurnRate() {
        CameraPathImp path = plannedPath();

        double budgetPerStep = TURN_RATE_DEGREES_PER_SECOND * DENSE_STEP_MS / 1_000.0D;
        CameraPose previous = path.poseAt(3_000L);
        for (long timeMs = 3_000L + DENSE_STEP_MS; timeMs <= 7_000L; timeMs += DENSE_STEP_MS) {
            CameraPose current = path.poseAt(timeMs);
            Assertions.assertThat((double) Math.abs(yawDelta(previous.yaw(), current.yaw())))
                    .as("yaw step at %d ms", timeMs)
                    .isLessThanOrEqualTo(budgetPerStep + 1.0E-3D);
            Assertions.assertThat((double) Math.abs(current.pitch() - previous.pitch()))
                    .as("pitch step at %d ms", timeMs)
                    .isLessThanOrEqualTo(budgetPerStep + 1.0E-3D);
            previous = current;
        }
    }

    @Test
    @DisplayName("the ride is continuous at the very instant of the handoff")
    void noJumpAtTheHandoffInstant() {
        CameraPathImp path = plannedPath();

        double stepAcrossTheBoundary = distance(path.poseAt(4_000L - DENSE_STEP_MS), path.poseAt(4_000L));

        Assertions.assertThat(stepAcrossTheBoundary).isLessThan(0.4D);
    }

    @Test
    @DisplayName("scrubbing backwards answers exactly what playing forwards answered")
    void reverseQueriesAnswerIdentically() {
        CameraPathImp path = plannedPath();

        List<CameraPose> forwards = new ArrayList<>();
        for (long timeMs = 0L; timeMs <= 16_000L; timeMs += 125L) {
            forwards.add(path.poseAt(timeMs));
        }
        List<CameraPose> backwards = new ArrayList<>();
        for (long timeMs = 16_000L; timeMs >= 0L; timeMs -= 125L) {
            backwards.add(path.poseAt(timeMs));
        }

        for (int index = 0; index < forwards.size(); index++) {
            CameraPose forward = forwards.get(index);
            CameraPose backward = backwards.get(backwards.size() - 1 - index);
            Assertions.assertThat(backward).isEqualTo(forward);
        }
    }

    private static double distance(CameraPose from, CameraPose to) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double dz = to.z() - from.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float yawDelta(float fromYaw, float toYaw) {
        float delta = (toYaw - fromYaw) % 360.0f;
        if (delta > 180.0f) {
            delta -= 360.0f;
        }
        if (delta < -180.0f) {
            delta += 360.0f;
        }
        return delta;
    }
}
