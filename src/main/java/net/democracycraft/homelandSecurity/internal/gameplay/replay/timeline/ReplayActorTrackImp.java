package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable implementation of {@link ReplayActorTrack}.
 * <p>
 * {@link #poseAt(long)} is deliberately a pure function over a binary search - no cursor, no memory
 * of the last query. A cursor would be faster for forward playback and wrong for everything else:
 * the playhead scrubs, reverses and jumps, and the contract is that the same instant gives the same
 * pose whichever direction it was reached from.
 */
public final class ReplayActorTrackImp implements ReplayActorTrack {

    private final UUID actorUniqueIdentifier;
    private final List<ReplayKeyframe> keyframes;

    public ReplayActorTrackImp(@NotNull UUID actorUniqueIdentifier, @NotNull List<? extends ReplayKeyframe> keyframes) {
        Objects.requireNonNull(actorUniqueIdentifier, "actorUniqueIdentifier");
        Objects.requireNonNull(keyframes, "keyframes");
        if (keyframes.isEmpty()) {
            // An empty track has no pose to clamp to, so poseAt could only invent one. An actor
            // with nothing to do simply gets no track.
            throw new IllegalArgumentException("a track needs at least one keyframe");
        }
        List<ReplayKeyframe> sorted = new ArrayList<>(keyframes);
        sorted.sort(Comparator.comparingLong(ReplayKeyframe::getTimeMs));
        this.actorUniqueIdentifier = actorUniqueIdentifier;
        this.keyframes = List.copyOf(sorted);
    }

    @Override
    public @NotNull UUID getActorUniqueIdentifier() {
        return actorUniqueIdentifier;
    }

    @Override
    public @NotNull List<ReplayKeyframe> getKeyframes() {
        return keyframes;
    }

    @Override
    public @NotNull ReplayPose poseAt(long playheadMs) {
        ReplayKeyframe first = keyframes.getFirst();
        if (playheadMs <= first.getTimeMs()) {
            return poseOf(first);
        }
        ReplayKeyframe last = keyframes.getLast();
        if (playheadMs >= last.getTimeMs()) {
            return poseOf(last);
        }

        int afterIndex = indexOfFirstAfter(playheadMs);
        ReplayKeyframe from = keyframes.get(afterIndex - 1);
        ReplayKeyframe to = keyframes.get(afterIndex);

        if (to.isTeleportArrival()) {
            // The implied movement was faster than walking can honestly show, so the actor holds
            // where it was; the snap happens the instant the playhead crosses 'to'.
            return poseOf(from);
        }

        double fraction = (playheadMs - from.getTimeMs()) / (double) (to.getTimeMs() - from.getTimeMs());
        double x = lerp(from.getX(), to.getX(), fraction);
        double y = lerp(from.getY(), to.getY(), fraction);
        double z = lerp(from.getZ(), to.getZ(), fraction);
        // Yaw takes the shortest way round the circle: 170 to -170 is a 20-degree turn through
        // 180, not a 340-degree spin through 0. The result is left unnormalized; the client wraps.
        float yaw = from.getYaw() + shortestYawDelta(from.getYaw(), to.getYaw()) * (float) fraction;
        float pitch = from.getPitch() + (to.getPitch() - from.getPitch()) * (float) fraction;
        // The approach shows the destination keyframe's item: the actor draws the weapon on the
        // way in rather than conjuring it at the moment of the swing.
        return new ReplayPoseImp(x, y, z, yaw, pitch, to.getHeldItemBytes());
    }

    /**
     * The index of the first keyframe strictly after {@code playheadMs}. Only called once the edge
     * clamps have established {@code first.time < playheadMs < last.time}, which is what makes both
     * bounds of the search valid.
     */
    private int indexOfFirstAfter(long playheadMs) {
        int low = 0;                        // invariant: keyframes[low].time <= playheadMs
        int high = keyframes.size() - 1;    // invariant: keyframes[high].time > playheadMs
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (keyframes.get(mid).getTimeMs() <= playheadMs) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    private static @NotNull ReplayPose poseOf(@NotNull ReplayKeyframe keyframe) {
        return new ReplayPoseImp(
                keyframe.getX(),
                keyframe.getY(),
                keyframe.getZ(),
                keyframe.getYaw(),
                keyframe.getPitch(),
                keyframe.getHeldItemBytes());
    }

    private static double lerp(double from, double to, double fraction) {
        return from + (to - from) * fraction;
    }

    private static float shortestYawDelta(float fromYaw, float toYaw) {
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
