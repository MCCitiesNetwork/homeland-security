package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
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

        Assertions.assertThat(pose.x()).isEqualTo(10.5);
        Assertions.assertThat(pose.y()).isEqualTo(64.0);
        Assertions.assertThat(pose.z()).isEqualTo(-20.25);
        Assertions.assertThat(pose.yaw()).isEqualTo(30.0f);
        Assertions.assertThat(pose.pitch()).isEqualTo(5.0f);
        Assertions.assertThat(pose.heldItemBytes()).isEqualTo(FIRST_ITEM);
    }

    @Test
    void clampsAfterTheLastKeyframe() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        ReplayPose pose = track.poseAt(75_000);

        Assertions.assertThat(pose.x()).isEqualTo(16.5);
        Assertions.assertThat(pose.y()).isEqualTo(66.0);
        Assertions.assertThat(pose.z()).isEqualTo(-14.25);
        Assertions.assertThat(pose.yaw()).isEqualTo(90.0f);
        Assertions.assertThat(pose.pitch()).isEqualTo(15.0f);
        Assertions.assertThat(pose.heldItemBytes()).isEqualTo(SECOND_ITEM);
    }

    @Test
    void lerpsPositionAndPitchLinearlyBetweenKeyframes() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        ReplayPose pose = track.poseAt(45_000);

        Assertions.assertThat(pose.x()).isEqualTo(13.5);
        Assertions.assertThat(pose.y()).isEqualTo(65.0);
        Assertions.assertThat(pose.z()).isEqualTo(-17.25);
        Assertions.assertThat(pose.pitch()).isCloseTo(10.0f, Assertions.within(1.0E-4f));
    }

    @Test
    @DisplayName("yaw lerps the short way round: 170 to -170 goes through 180, not through 0")
    void yawTakesTheShortestAngularPath() {
        ReplayActorTrackImp track = new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(40_000, 10.5, 64.0, -20.25, 170.0f, 0.0f, FIRST_ITEM),
                keyframe(50_000, 16.5, 66.0, -14.25, -170.0f, 0.0f, SECOND_ITEM)));

        // A 20-degree turn, not a 340-degree spin: a quarter of the way in is 175, halfway is 180.
        Assertions.assertThat(track.poseAt(42_500).yaw()).isCloseTo(175.0f, Assertions.within(1.0E-3f));
        Assertions.assertThat(track.poseAt(45_000).yaw()).isCloseTo(180.0f, Assertions.within(1.0E-3f));
    }

    @Test
    @DisplayName("a teleport arrival holds the earlier pose until the playhead crosses it")
    void teleportArrivalHoldsTheEarlierPose() {
        ReplayActorTrackImp track = twoKeyframeTrack(true);

        ReplayPose held = track.poseAt(49_999);
        Assertions.assertThat(held.x()).isEqualTo(10.5);
        Assertions.assertThat(held.y()).isEqualTo(64.0);
        Assertions.assertThat(held.z()).isEqualTo(-20.25);
        Assertions.assertThat(held.yaw()).isEqualTo(30.0f);
        Assertions.assertThat(held.heldItemBytes()).isEqualTo(FIRST_ITEM);

        // The snap lands the instant the arrival keyframe is reached.
        ReplayPose snapped = track.poseAt(50_000);
        Assertions.assertThat(snapped.x()).isEqualTo(16.5);
        Assertions.assertThat(snapped.z()).isEqualTo(-14.25);
    }

    @Test
    @DisplayName("the actor draws the destination keyframe's item on the way in")
    void heldItemIsDrawnOnTheApproach() {
        ReplayActorTrackImp track = twoKeyframeTrack(false);

        Assertions.assertThat(track.poseAt(45_000).heldItemBytes())
                .as("mid-approach the hand already shows what the next keyframe swings")
                .isEqualTo(SECOND_ITEM);
        Assertions.assertThat(track.poseAt(30_000).heldItemBytes())
                .as("before the track begins, the clamp answers the first keyframe whole")
                .isEqualTo(FIRST_ITEM);
        Assertions.assertThat(track.poseAt(90_000).heldItemBytes())
                .as("at and after the last keyframe, its own item")
                .isEqualTo(SECOND_ITEM);
    }

    @Test
    void rejectsAnEmptyTrack() {
        Assertions.assertThatThrownBy(() -> new ReplayActorTrackImp(ACTOR, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sortsKeyframesOnConstruction() {
        ReplayActorTrackImp track = new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(50_000, 16.5, 66.0, -14.25, 90.0f, 15.0f, SECOND_ITEM),
                keyframe(40_000, 10.5, 64.0, -20.25, 30.0f, 5.0f, FIRST_ITEM)));

        Assertions.assertThat(track.keyframes())
                .extracting(ReplayKeyframe::timeMs)
                .containsExactly(40_000L, 50_000L);
    }

    private static ReplayActorTrackImp twoKeyframeTrack(boolean secondIsTeleport) {
        return new ReplayActorTrackImp(ACTOR, List.of(
                keyframe(40_000, 10.5, 64.0, -20.25, 30.0f, 5.0f, FIRST_ITEM),
                new ReplayKeyframeImp(50_000, 16.5, 66.0, -14.25, 90.0f, 15.0f, SECOND_ITEM,
                        secondIsTeleport, Set.of())));
    }

    private static ReplayKeyframeImp keyframe(
            long timeMs, double x, double y, double z, float yaw, float pitch, byte[] heldItemBytes) {
        return new ReplayKeyframeImp(timeMs, x, y, z, yaw, pitch, heldItemBytes, false, Set.of());
    }

    private static void assertSamePose(ReplayPose actual, ReplayPose expected) {
        Assertions.assertThat(actual.x()).isEqualTo(expected.x());
        Assertions.assertThat(actual.y()).isEqualTo(expected.y());
        Assertions.assertThat(actual.z()).isEqualTo(expected.z());
        Assertions.assertThat(actual.yaw()).isEqualTo(expected.yaw());
        Assertions.assertThat(actual.pitch()).isEqualTo(expected.pitch());
        Assertions.assertThat(actual.heldItemBytes()).isEqualTo(expected.heldItemBytes());
    }
}
