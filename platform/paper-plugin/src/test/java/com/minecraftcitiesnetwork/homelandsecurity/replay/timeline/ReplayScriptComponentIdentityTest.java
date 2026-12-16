package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayScriptComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

/**
 * What each script kind says it is. The four are components so a replay can index and name its
 * parts uniformly, and the whole point of answering from {@link ReplayComponentKeys} is that a
 * timeline carrying thousands of keyframes pays nothing for it - so these tests pin the shared
 * instance, not merely an equal value.
 */
class ReplayScriptComponentIdentityTest {

    @Test
    void aKeyframeIsAKeyframeShapedScriptComponent() {
        ReplayKeyframeImp keyframe = keyframe(1_000L);

        Assertions.assertThat(keyframe.namespaceKey()).isSameAs(ReplayComponentKeys.KEYFRAME);
        Assertions.assertThat(keyframe.name()).isSameAs(ReplayComponentKeys.KEYFRAME_NAME);
        Assertions.assertThat(keyframe.description()).isSameAs(ReplayComponentKeys.KEYFRAME_DESCRIPTION);
        Assertions.assertThat(keyframe).isInstanceOf(ReplayScriptComponent.class);
        Assertions.assertThat(keyframe)
                .as("the script side has no identity and no lifecycle - only the stage does")
                .isNotInstanceOf(ReplayStageComponent.class);
    }

    @Test
    void aTrackIsATrackShapedScriptComponent() {
        ReplayActorTrackImp track = track();

        Assertions.assertThat(track.namespaceKey()).isSameAs(ReplayComponentKeys.ACTOR_TRACK);
        Assertions.assertThat(track.name()).isSameAs(ReplayComponentKeys.ACTOR_TRACK_NAME);
        Assertions.assertThat(track.description()).isSameAs(ReplayComponentKeys.ACTOR_TRACK_DESCRIPTION);
        Assertions.assertThat(track).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    void aTimelineIsATimelineShapedScriptComponent() {
        ReplayTimelineImp timeline = new ReplayTimelineImp(4_000L, Players.OVERWORLD, List.of(track()));

        Assertions.assertThat(timeline.namespaceKey()).isSameAs(ReplayComponentKeys.TIMELINE);
        Assertions.assertThat(timeline.name()).isSameAs(ReplayComponentKeys.TIMELINE_NAME);
        Assertions.assertThat(timeline.description()).isSameAs(ReplayComponentKeys.TIMELINE_DESCRIPTION);
        Assertions.assertThat(timeline).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    void aProjectileShotIsAShotShapedScriptComponent() {
        ReplayProjectileShotImp shot =
                new ReplayProjectileShotImp(new byte[] {7, 8}, 12.5, 66.0, -3.25, 4);

        Assertions.assertThat(shot.namespaceKey()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT);
        Assertions.assertThat(shot.name()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT_NAME);
        Assertions.assertThat(shot.description()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT_DESCRIPTION);
        Assertions.assertThat(shot).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    @DisplayName("the four kinds are told apart by their key, and no two share one")
    void theFourKindsAreDistinct() {
        Assertions.assertThat(List.of(
                ReplayComponentKeys.TIMELINE,
                ReplayComponentKeys.ACTOR_TRACK,
                ReplayComponentKeys.KEYFRAME,
                ReplayComponentKeys.PROJECTILE_SHOT))
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("two keyframes answer the very same key and name, never a fresh one each")
    void keyframesShareOneKeyAndName() {
        ReplayComponent first = keyframe(1_000L);
        ReplayComponent second = keyframe(2_000L);

        // Identity, not equality: a timeline holds thousands of these, and an implementation that
        // built a key per keyframe would still pass an equality check while allocating all of them.
        Assertions.assertThat(first.namespaceKey()).isSameAs(second.namespaceKey());
        Assertions.assertThat(first.name()).isSameAs(second.name());
        Assertions.assertThat(first.description()).isSameAs(second.description());
    }

    private static ReplayActorTrackImp track() {
        return new ReplayActorTrackImp(Players.ALICE, List.of(keyframe(1_000L), keyframe(2_000L)));
    }

    private static ReplayKeyframeImp keyframe(long timeMs) {
        return new ReplayKeyframeImp(
                timeMs, 10.5, 64.0, -20.25, 30.0f, 5.0f, new byte[] {11, 12}, false, Set.of());
    }
}
