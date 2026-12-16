package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The cut list for pause skipping: which stretches of a timeline show something happening, computed
 * once from the timeline and never again - playback queries it every tick, so the work happens here.
 * <p>
 * Activity is the union, over every track, of two kinds of window:
 * <ul>
 *   <li><b>Movement</b> - a consecutive keyframe pair whose positions differ beyond the configured epsilon
 *       is active over {@code [t1, t2]}. Under the idle-then-walk timing model that is exactly where
 *       walking happens; a pair at the same position is an arrival followed by its hold, which is
 *       the dead time this class exists to find.</li>
 *   <li><b>Effects</b> - a keyframe carrying any effect (a swing, a hurt, a death, a shot) is active
 *       at its own instant {@code [t, t]}, even when the actor stands still for it.</li>
 * </ul>
 * Every window is padded by the margin on both sides, clamped to {@code [0, durationMs]}, and
 * overlapping or touching windows are merged. The consequence playback relies on: <b>a dead stretch
 * contains no effect keyframe</b> - every effect sits at least a margin inside an active interval -
 * so a jump across dead time can never sweep an effect the viewer should have seen.
 * <p>
 * A timeline with no activity at all (possible: a lead-in only) degrades to one interval covering
 * the whole duration. Everything reads as active and skipping changes nothing, which is the honest
 * answer - there is no action to cut to, and jumping to the end would finish a replay the moment it
 * starts.
 */
public final class ReplayActivityIntervals {

    /** One merged active stretch, inclusive on both ends. */
    public record ActivityInterval(long startMs, long endMs) {

        public boolean contains(long timeMs) {
            return timeMs >= startMs && timeMs <= endMs;
        }
    }

    private final long durationMs;

    /**
     * Below this, a position difference is not something a viewer can see - so it is not activity
     * worth protecting from the cut. Perceptual on purpose, not float-noise scale: recorded
     * positions of a player standing still jitter by whole centimetres, and a millimetre epsilon
     * dutifully kept ten-second stretches alive around movement nobody could perceive. A value,
     * not a supplier: the cut list is computed once and never recomputed, so a later reload tunes
     * the next replay rather than resizing this one's intervals under a running playhead.
     */
    private final double positionEpsilonBlocks;

    /** Sorted, non-overlapping, clamped to {@code [0, durationMs]}; never empty. */
    private final @NotNull List<ActivityInterval> intervals;

    /**
     * @param marginMs              stillness kept on each side of every window before merging
     * @param positionEpsilonBlocks how far two positions must differ to count as movement
     */
    public ReplayActivityIntervals(
            @NotNull ReplayTimeline timeline,
            long marginMs,
            double positionEpsilonBlocks
    ) {
        Objects.requireNonNull(timeline, "timeline");
        this.durationMs = timeline.durationMs();
        this.positionEpsilonBlocks = positionEpsilonBlocks;
        this.intervals = mergeWindows(collectPaddedWindows(timeline, Math.max(0L, marginMs)));
    }

    /** The merged active intervals, sorted and non-overlapping. Exposed for tests and diagnostics. */
    public @NotNull List<ActivityInterval> intervals() {
        return intervals;
    }

    /** Whether the instant lies inside an active interval, edges included. */
    public boolean isInsideActivity(long timeMs) {
        // Linear scan on purpose: a fight yields a handful of merged intervals, and a binary
        // search would be more code guarding against fewer than ten comparisons.
        for (ActivityInterval interval : intervals) {
            if (interval.contains(timeMs)) {
                return true;
            }
            if (interval.startMs() > timeMs) {
                break; // sorted: nothing later can contain an earlier instant
            }
        }
        return false;
    }

    /**
     * The start of the first active interval strictly after the instant - the trimmed edge a
     * forward jump lands on. {@code durationMs} when no activity remains, so the caller's normal
     * end-of-timeline handling takes over.
     */
    public long nextActiveTimeAfter(long timeMs) {
        for (ActivityInterval interval : intervals) {
            if (interval.startMs() > timeMs) {
                return interval.startMs();
            }
        }
        return durationMs;
    }

    /**
     * The end of the last active interval strictly before the instant - the trimmed edge a reverse
     * jump lands on. {@code 0} when no activity precedes it, so the caller's normal
     * start-of-timeline handling takes over.
     */
    public long previousActiveTimeBefore(long timeMs) {
        long previousEndMs = 0L;
        for (ActivityInterval interval : intervals) {
            if (interval.endMs() < timeMs) {
                previousEndMs = interval.endMs();
            } else {
                break; // sorted: every later interval ends even later
            }
        }
        return previousEndMs;
    }

    /** Every raw activity window across every track, already padded and clamped, in no order. */
    private @NotNull List<ActivityInterval> collectPaddedWindows(@NotNull ReplayTimeline timeline, long marginMs) {
        List<ActivityInterval> windows = new ArrayList<>();
        for (ReplayActorTrack track : timeline.tracks()) {
            addPaddedWindowsOf(windows, track.keyframes(), marginMs);
        }
        return windows;
    }

    private void addPaddedWindowsOf(@NotNull List<ActivityInterval> windows, @NotNull List<ReplayKeyframe> keyframes, long marginMs) {
        for (int index = 0; index < keyframes.size(); index++) {
            ReplayKeyframe keyframe = keyframes.get(index);
            if (!keyframe.effects().isEmpty()) {
                addPaddedWindow(windows, keyframe.timeMs(), keyframe.timeMs(), marginMs);
            }
            if (index + 1 < keyframes.size()) {
                ReplayKeyframe next = keyframes.get(index + 1);
                if (positionsDiffer(keyframe, next)) {
                    addPaddedWindow(windows, keyframe.timeMs(), next.timeMs(), marginMs);
                }
            }
        }
    }

    private void addPaddedWindow(@NotNull List<ActivityInterval> windows, long fromMs, long toMs, long marginMs) {
        long startMs = Math.max(0L, fromMs - marginMs);
        long endMs = Math.min(durationMs, toMs + marginMs);
        if (startMs <= endMs) { // a keyframe past the duration clamps into nothing; drop it
            windows.add(new ActivityInterval(startMs, endMs));
        }
    }

    private boolean positionsDiffer(@NotNull ReplayKeyframe first, @NotNull ReplayKeyframe second) {
        return Math.abs(first.x() - second.x()) > positionEpsilonBlocks
                || Math.abs(first.y() - second.y()) > positionEpsilonBlocks
                || Math.abs(first.z() - second.z()) > positionEpsilonBlocks;
    }

    /** Sorts the windows and merges every overlapping or touching pair; the all-idle degrade lives here. */
    private @NotNull List<ActivityInterval> mergeWindows(@NotNull List<ActivityInterval> windows) {
        if (windows.isEmpty()) {
            return List.of(new ActivityInterval(0L, durationMs));
        }
        windows.sort((left, right) -> Long.compare(left.startMs(), right.startMs()));

        List<ActivityInterval> merged = new ArrayList<>();
        ActivityInterval current = windows.get(0);
        for (int index = 1; index < windows.size(); index++) {
            ActivityInterval window = windows.get(index);
            if (window.startMs() <= current.endMs()) {
                // Overlapping or touching: [a,b][b,c] is one uninterrupted stretch of activity.
                if (window.endMs() > current.endMs()) {
                    current = new ActivityInterval(current.startMs(), window.endMs());
                }
            } else {
                merged.add(current);
                current = window;
            }
        }
        merged.add(current);
        return List.copyOf(merged);
    }
}
