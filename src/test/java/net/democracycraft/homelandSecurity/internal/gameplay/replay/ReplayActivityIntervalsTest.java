package net.democracycraft.homelandSecurity.internal.gameplay.replay;

import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.ReplayActivityIntervals.ActivityInterval;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline.ReplayActorTrackImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline.ReplayKeyframeImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline.ReplayTimelineImp;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The cut list of {@link ReplayActivityIntervals}, computed over production timeline classes:
 * movement between differing positions is active, a hold at one position is dead, an effect is
 * active even standing still, every window carries the margin, and the merged result is what a
 * skip actually jumps by.
 */
class ReplayActivityIntervalsTest {

    private static final long DURATION_MS = 10_000L;
    private static final long MARGIN_MS = 500L;

    /** The shipped {@code activity-position-epsilon-blocks}: half a decimetre, a perceptible step. */
    private static final double POSITION_EPSILON = 0.05D;

    private static ReplayKeyframe keyframe(long timeMs, double x, double y, double z) {
        return new ReplayKeyframeImp(timeMs, x, y, z, 35.0f, 10.0f, new byte[0], false, Set.of(), null);
    }

    private static ReplayKeyframe effectKeyframe(long timeMs, double x, double y, double z) {
        return new ReplayKeyframeImp(timeMs, x, y, z, 35.0f, 10.0f, new byte[0], false,
                Set.of(ReplayKeyframeEffect.SWING), null);
    }

    private static ReplayTimeline timelineOf(List<List<ReplayKeyframe>> tracks) {
        return new ReplayTimelineImp(DURATION_MS, UUID.randomUUID(),
                tracks.stream().map(keyframes -> new ReplayActorTrackImp(UUID.randomUUID(), keyframes)).toList());
    }

    @Test
    void movementBetweenDifferingPositionsIsActivePaddedByTheMargin() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(2_000L, 10.0D, 64.0D, 10.0D),
                keyframe(3_000L, 14.0D, 64.0D, 10.0D), // a walk of four blocks
                keyframe(9_000L, 14.0D, 64.0D, 10.0D)  // then a long hold at the arrival
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(1_500L, 3_500L));
        assertThat(intervals.isInsideActivity(1_500L)).isTrue();  // edges are active, inclusively
        assertThat(intervals.isInsideActivity(3_500L)).isTrue();
        assertThat(intervals.isInsideActivity(1_499L)).isFalse();
        assertThat(intervals.isInsideActivity(6_000L)).isFalse(); // the hold is dead
    }

    @Test
    void samePositionKeyframesAreDeadBetweenTheMargins() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(0L, 5.0D, 60.0D, 5.0D),
                keyframe(1_000L, 9.0D, 60.0D, 5.0D),  // walk
                keyframe(8_000L, 9.0D, 60.0D, 5.0D),  // seven seconds of standing still
                keyframe(9_000L, 13.0D, 60.0D, 5.0D)  // walk again
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        assertThat(intervals.getIntervals()).containsExactly(
                new ActivityInterval(0L, 1_500L), // the leading margin clamps at zero
                new ActivityInterval(7_500L, 9_500L));
        assertThat(intervals.isInsideActivity(4_000L)).isFalse();
        // The jump queries land on the trimmed edges of the dead stretch:
        assertThat(intervals.nextActiveTimeAfter(1_600L)).isEqualTo(7_500L);
        assertThat(intervals.previousActiveTimeBefore(7_400L)).isEqualTo(1_500L);
        // ... and past the last or before the first activity they defer to the timeline bounds:
        assertThat(intervals.nextActiveTimeAfter(9_600L)).isEqualTo(DURATION_MS);
        assertThat(intervals.previousActiveTimeBefore(100L)).isZero();
    }

    @Test
    void positionJitterBelowTheEpsilonIsNotMovement() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(1_000L, 20.0D, 70.0D, 20.0D),
                keyframe(2_000L, 20.0001D, 70.0001D, 20.0001D), // float noise, not a step
                keyframe(3_000L, 25.0D, 70.0D, 20.0D)           // a real walk
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        // Only the real walk produced a window; had the jitter counted, activity would begin at 500.
        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(1_500L, 3_500L));
    }

    @Test
    void effectKeyframeInsideAStillStretchIsActiveAtItsInstant() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(0L, 30.0D, 64.0D, 30.0D),
                effectKeyframe(2_000L, 30.0D, 64.0D, 30.0D), // a swing without moving a step
                keyframe(5_000L, 30.0D, 64.0D, 30.0D)
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(1_500L, 2_500L));
        assertThat(intervals.isInsideActivity(2_000L)).isTrue();
        assertThat(intervals.isInsideActivity(1_000L)).isFalse();
    }

    @Test
    void overlappingAndTouchingWindowsAcrossTracksMergeIntoOne() {
        ReplayTimeline timeline = timelineOf(List.of(
                List.of( // one actor walks twice, with a gap
                        keyframe(1_000L, 0.0D, 64.0D, 0.0D),
                        keyframe(2_000L, 6.0D, 64.0D, 0.0D),
                        keyframe(4_000L, 6.0D, 64.0D, 0.0D),
                        keyframe(5_000L, 12.0D, 64.0D, 0.0D)),
                List.of( // the other walks through that gap
                        keyframe(1_800L, 50.0D, 70.0D, 50.0D),
                        keyframe(3_000L, 55.0D, 70.0D, 50.0D))
        ));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        // [500,2500], [1300,3500] and [3500,5500]: the first two overlap, the third touches -
        // one uninterrupted stretch of activity, so one interval.
        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(500L, 5_500L));
    }

    @Test
    void allIdleTimelineDegradesToOneFullyActiveInterval() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(1_000L, 40.0D, 65.0D, 40.0D),
                keyframe(9_000L, 40.0D, 65.0D, 40.0D)
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);

        // Nothing ever happens, so nothing is skippable: everything reads as active and a skip
        // changes nothing, rather than jumping a fresh replay straight to its end.
        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(0L, DURATION_MS));
        assertThat(intervals.isInsideActivity(0L)).isTrue();
        assertThat(intervals.isInsideActivity(5_000L)).isTrue();
        assertThat(intervals.isInsideActivity(DURATION_MS)).isTrue();
    }

    @Test
    void aBiggerConfiguredEpsilonReadsASmallDriftAsDeadTime() {
        // Half a block covered over a second. Under the shipped epsilon that is movement and the
        // stretch is protected from the cut; a server that says a drift this small is not worth
        // watching must get a cut list that agrees, or the setting would be decoration.
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(2_000L, 10.0D, 64.0D, 10.0D),
                keyframe(3_000L, 10.5D, 64.0D, 10.0D)
        )));

        ReplayActivityIntervals asMovement = new ReplayActivityIntervals(timeline, MARGIN_MS, POSITION_EPSILON);
        ReplayActivityIntervals asStillness = new ReplayActivityIntervals(timeline, MARGIN_MS, 1.0D);

        assertThat(asMovement.getIntervals()).containsExactly(new ActivityInterval(1_500L, 3_500L));
        assertThat(asMovement.isInsideActivity(2_500L)).isTrue();
        // With nothing left that counts as activity, the all-idle degrade takes over: everything
        // reads as active, so a skip cuts nothing rather than jumping the replay to its end.
        assertThat(asStillness.getIntervals()).containsExactly(new ActivityInterval(0L, DURATION_MS));
    }

    @Test
    void marginsClampToTheTimelineBounds() {
        ReplayTimeline timeline = timelineOf(List.of(List.of(
                keyframe(200L, 1.0D, 64.0D, 1.0D),
                keyframe(9_900L, 90.0D, 64.0D, 90.0D) // one long walk spanning nearly everything
        )));

        ReplayActivityIntervals intervals = new ReplayActivityIntervals(timeline, 750L, POSITION_EPSILON);

        assertThat(intervals.getIntervals()).containsExactly(new ActivityInterval(0L, DURATION_MS));
    }
}
