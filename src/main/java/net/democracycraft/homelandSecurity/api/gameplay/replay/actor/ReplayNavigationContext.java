package net.democracycraft.homelandSecurity.api.gameplay.replay.actor;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import org.jetbrains.annotations.NotNull;

/**
 * The segment the playhead currently sits in: the keyframe behind it and the keyframe ahead of
 * it in timeline order, plus the instant itself. This is what lets an actor move like a mob
 * instead of like a point on a line - the segment names where it is coming from and where it must
 * be next, and the actor resolves the route between them against the live world, walking the
 * route by the same time fraction the straight lerp would have used. Identical in reverse: the
 * segment is ordered by timeline time, not by travel direction, so one cached route serves both.
 *
 * @param fromKeyframe the segment's earlier keyframe - where the actor departed
 * @param toKeyframe   the segment's later keyframe - where it must arrive, on that keyframe's instant
 * @param playheadMs   the playhead, inside {@code [fromKeyframe.time, toKeyframe.time]}
 */
public record ReplayNavigationContext(
        @NotNull ReplayKeyframe fromKeyframe,
        @NotNull ReplayKeyframe toKeyframe,
        long playheadMs
) {

    /** How far through the segment the playhead sits, in {@code [0, 1]}. */
    public double progress() {
        long spanMs = toKeyframe.getTimeMs() - fromKeyframe.getTimeMs();
        if (spanMs <= 0) {
            return 1.0D;
        }
        return Math.clamp((playheadMs - fromKeyframe.getTimeMs()) / (double) spanMs, 0.0D, 1.0D);
    }
}
