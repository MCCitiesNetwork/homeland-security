package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayStageComponent;
import net.democracycraft.homelandSecurity.fixtures.Players;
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

        assertThat(keyframe.getNamespaceKey()).isSameAs(ReplayComponentKeys.KEYFRAME);
        assertThat(keyframe.getName()).isSameAs(ReplayComponentKeys.KEYFRAME_NAME);
        assertThat(keyframe.getDescription()).isSameAs(ReplayComponentKeys.KEYFRAME_DESCRIPTION);
        assertThat(keyframe).isInstanceOf(ReplayScriptComponent.class);
        assertThat(keyframe)
                .as("the script side has no identity and no lifecycle - only the stage does")
                .isNotInstanceOf(ReplayStageComponent.class);
    }

    @Test
    void aTrackIsATrackShapedScriptComponent() {
        ReplayActorTrackImp track = track();

        assertThat(track.getNamespaceKey()).isSameAs(ReplayComponentKeys.ACTOR_TRACK);
        assertThat(track.getName()).isSameAs(ReplayComponentKeys.ACTOR_TRACK_NAME);
        assertThat(track.getDescription()).isSameAs(ReplayComponentKeys.ACTOR_TRACK_DESCRIPTION);
        assertThat(track).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    void aTimelineIsATimelineShapedScriptComponent() {
        ReplayTimelineImp timeline = new ReplayTimelineImp(4_000L, Players.OVERWORLD, List.of(track()));

        assertThat(timeline.getNamespaceKey()).isSameAs(ReplayComponentKeys.TIMELINE);
        assertThat(timeline.getName()).isSameAs(ReplayComponentKeys.TIMELINE_NAME);
        assertThat(timeline.getDescription()).isSameAs(ReplayComponentKeys.TIMELINE_DESCRIPTION);
        assertThat(timeline).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    void aProjectileShotIsAShotShapedScriptComponent() {
        ReplayProjectileShotImp shot =
                new ReplayProjectileShotImp(new byte[] {7, 8}, 12.5, 66.0, -3.25, 4);

        assertThat(shot.getNamespaceKey()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT);
        assertThat(shot.getName()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT_NAME);
        assertThat(shot.getDescription()).isSameAs(ReplayComponentKeys.PROJECTILE_SHOT_DESCRIPTION);
        assertThat(shot).isInstanceOf(ReplayScriptComponent.class);
    }

    @Test
    @DisplayName("the four kinds are told apart by their key, and no two share one")
    void theFourKindsAreDistinct() {
        assertThat(List.of(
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
        assertThat(first.getNamespaceKey()).isSameAs(second.getNamespaceKey());
        assertThat(first.getName()).isSameAs(second.getName());
        assertThat(first.getDescription()).isSameAs(second.getDescription());
    }

    private static ReplayActorTrackImp track() {
        return new ReplayActorTrackImp(Players.ALICE, List.of(keyframe(1_000L), keyframe(2_000L)));
    }

    private static ReplayKeyframeImp keyframe(long timeMs) {
        return new ReplayKeyframeImp(
                timeMs, 10.5, 64.0, -20.25, 30.0f, 5.0f, new byte[] {11, 12}, false, Set.of(), null);
    }
}
