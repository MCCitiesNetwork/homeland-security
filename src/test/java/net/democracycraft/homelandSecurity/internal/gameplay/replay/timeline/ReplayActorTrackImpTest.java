package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import net.democracycraft.homelandSecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The interpolation contract of a track: a pure function of the playhead time. Playback scrubs,
 * reverses and jumps, so any answer that depends on where the playhead came from - a cursor, a
 * cached segment - makes reverse playback show a different fight than forward did.
 */
class ReplayActorTrackImpTest {

    private static final UUID ACTOR = Players.ALICE;

    /** Distinct per keyframe, so a pose built from the wrong end of a lerp is visible. */
    private static final byte[] FIRST_ITEM = {11, 12};
    private static final byte[] SECOND_ITEM = {21, 22};

    @Test
    @DisplayName("the same instant gives the same pose whichever way the playhead came")
    void poseAtIsPureOverThePlayhead() {
        ReplayActorTrackImp track = new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(40_000, 10.5, 64.0, -20.25, 30.0f, 5.0f, FIRST_ITEM),
                keyframe(50_000, 16.5, 66.0, -14.25, 90.0f, 15.0f, SECOND_ITEM),
                keyframe(60_000, 22.5, 68.0, -8.25, 150.0f, 25.0f, FIRST_ITEM)));

        // Approach the instant from below and from above; a hidden cursor answers differently.
        track.poseAt(41_000);
        track.poseAt(44_500);
        ReplayPose forward = track.poseAt(47_500);
        track.poseAt(59_000);
        track.poseAt(52_000);
        ReplayPose backward = track.poseAt(47_500);

        assertSamePose(forward, backward);
    }

    @Test
    void clampsBeforeTheFirstKeyframe() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        ReplayPose pose = track.poseAt(39_000);

        assertThat(pose.getX()).isEqualTo(10.5);
        assertThat(pose.getY()).isEqualTo(64.0);
        assertThat(pose.getZ()).isEqualTo(-20.25);
        assertThat(pose.getYaw()).isEqualTo(30.0f);
        assertThat(pose.getPitch()).isEqualTo(5.0f);
        assertThat(pose.getHeldItemBytes()).isEqualTo(FIRST_ITEM);
    }

    @Test
    void clampsAfterTheLastKeyframe() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        ReplayPose pose = track.poseAt(75_000);

        assertThat(pose.getX()).isEqualTo(16.5);
        assertThat(pose.getY()).isEqualTo(66.0);
        assertThat(pose.getZ()).isEqualTo(-14.25);
        assertThat(pose.getYaw()).isEqualTo(90.0f);
        assertThat(pose.getPitch()).isEqualTo(15.0f);
        assertThat(pose.getHeldItemBytes()).isEqualTo(SECOND_ITEM);
    }

    @Test
    void lerpsPositionAndPitchLinearlyBetweenKeyframes() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        ReplayPose pose = track.poseAt(45_000);

        assertThat(pose.getX()).isEqualTo(13.5);
        assertThat(pose.getY()).isEqualTo(65.0);
        assertThat(pose.getZ()).isEqualTo(-17.25);
        assertThat(pose.getPitch()).isCloseTo(10.0f, within(1.0E-4f));
    }

    @Test
    @DisplayName("yaw lerps the short way round: 170 to -170 goes through 180, not through 0")
    void yawTakesTheShortestAngularPath() {
        ReplayActorTrackImp track = new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(40_000, 10.5, 64.0, -20.25, 170.0f, 0.0f, FIRST_ITEM),
                keyframe(50_000, 16.5, 66.0, -14.25, -170.0f, 0.0f, SECOND_ITEM)));

        // A 20-degree turn, not a 340-degree spin: a quarter of the way in is 175, halfway is 180.
        assertThat(track.poseAt(42_500).getYaw()).isCloseTo(175.0f, within(1.0E-3f));
        assertThat(track.poseAt(45_000).getYaw()).isCloseTo(180.0f, within(1.0E-3f));
    }

    @Test
    @DisplayName("a teleport arrival holds the earlier pose until the playhead crosses it")
    void teleportArrivalHoldsTheEarlierPose() {
        ReplayActorTrackImp track = twoKeyframeTrack(true);

        ReplayPose held = track.poseAt(49_999);
        assertThat(held.getX()).isEqualTo(10.5);
        assertThat(held.getY()).isEqualTo(64.0);
        assertThat(held.getZ()).isEqualTo(-20.25);
        assertThat(held.getYaw()).isEqualTo(30.0f);
        assertThat(held.getHeldItemBytes()).isEqualTo(FIRST_ITEM);

        // The snap lands the instant the arrival keyframe is reached.
        ReplayPose snapped = track.poseAt(50_000);
        assertThat(snapped.getX()).isEqualTo(16.5);
        assertThat(snapped.getZ()).isEqualTo(-14.25);
    }

    @Test
    @DisplayName("the actor draws the destination keyframe's item on the way in")
    void heldItemIsDrawnOnTheApproach() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        assertThat(track.poseAt(45_000).getHeldItemBytes())
                .as("mid-approach the hand already shows what the next keyframe swings")
                .isEqualTo(SECOND_ITEM);
        assertThat(track.poseAt(30_000).getHeldItemBytes())
                .as("before the track begins, the clamp answers the first keyframe whole")
                .isEqualTo(FIRST_ITEM);
        assertThat(track.poseAt(90_000).getHeldItemBytes())
                .as("at and after the last keyframe, its own item")
                .isEqualTo(SECOND_ITEM);
    }

    @Test
    void rejectsAnEmptyTrack() {
        assertThatThrownBy(() -> new ReplayActorTrackImp(ACTOR, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sortsKeyframesOnConstruction() {
        ReplayActorTrackImp track = new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(50_000, 16.5, 66.0, -14.25, 90.0f, 15.0f, SECOND_ITEM),
                keyframe(40_000, 10.5, 64.0, -20.25, 30.0f, 5.0f, FIRST_ITEM)));

        assertThat(track.getKeyframes())
                .extracting(ReplayKeyframe::getTimeMs)
                .containsExactly(40_000L, 50_000L);
    }

    private static ReplayActorTrackImp twoKeyframeTrack(boolean secondIsTeleport) {
        return new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(40_000, 10.5, 64.0, -20.25, 30.0f, 5.0f, FIRST_ITEM),
                new ReplayKeyframeImp(50_000, 16.5, 66.0, -14.25, 90.0f, 15.0f, SECOND_ITEM,
                        secondIsTeleport, Set.of(), null)));
    }

    private static ReplayKeyframeImp keyframe(
            long timeMs, double x, double y, double z, float yaw, float pitch, byte[] heldItemBytes) {
        return new ReplayKeyframeImp(timeMs, x, y, z, yaw, pitch, heldItemBytes, false, Set.of(), null);
    }

    private static void assertSamePose(ReplayPose actual, ReplayPose expected) {
        assertThat(actual.getX()).isEqualTo(expected.getX());
        assertThat(actual.getY()).isEqualTo(expected.getY());
        assertThat(actual.getZ()).isEqualTo(expected.getZ());
        assertThat(actual.getYaw()).isEqualTo(expected.getYaw());
        assertThat(actual.getPitch()).isEqualTo(expected.getPitch());
        assertThat(actual.getHeldItemBytes()).isEqualTo(expected.getHeldItemBytes());
    }
}
