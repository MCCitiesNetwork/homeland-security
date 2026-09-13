package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraFrame;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPath;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPose;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Immutable implementation of {@link CameraPath}: the authored frames, and the smooth pose between
 * any two of them.
 * <p>
 * Position rides a cardinal spline through the frame positions - Catmull-Rom at tension zero,
 * straight lines at tension one - with tangents scaled for the frames' real time spacing, so an
 * uneven roll (a detour's dense travel frames beside a half-second glide) still moves evenly.
 * <p>
 * Rotation is authored per frame and interpolated between them: each frame's ideal yaw and pitch
 * look from its position to its focus, and a single forward pass clamps every frame-to-frame turn
 * to the configured rate. Interpolating those precomputed angles keeps {@link #poseAt} a pure
 * function - the same instant answers the same pose whichever direction the playhead came from,
 * which is what makes reverse playback honest - while still guaranteeing a focus handoff pans at a
 * bounded rate instead of snapping. Yaw always takes the shortest way round the circle.
 */
final class CameraPathImp implements CameraPath {

    private final @NotNull List<CameraFrame> frames;
    private final long[] timesMs;
    private final CameraPoint[] positions;
    /** Tangent velocities in blocks per millisecond, one per frame, pre-scaled by the tension. */
    private final CameraPoint[] tangents;
    private final float[] yawDegrees;
    private final float[] pitchDegrees;

    /**
     * @param splineTension                how tightly the curve hugs the straight lines, 0 to 1
     * @param maxTurnRateDegreesPerSecond  the pan speed ceiling the rotation pass enforces
     */
    CameraPathImp(@NotNull List<? extends CameraFrame> frames, double splineTension, double maxTurnRateDegreesPerSecond) {
        Objects.requireNonNull(frames, "frames");
        if (frames.isEmpty()) {
            // An empty path has no pose to clamp to, so poseAt could only invent one; the
            // interface promises the frame list is never empty.
            throw new IllegalArgumentException("a camera path needs at least one frame");
        }
        for (int index = 1; index < frames.size(); index++) {
            if (frames.get(index).getTimeMs() <= frames.get(index - 1).getTimeMs()) {
                throw new IllegalArgumentException("camera frames must be strictly ascending by time; frame "
                        + index + " at " + frames.get(index).getTimeMs() + " ms follows "
                        + frames.get(index - 1).getTimeMs() + " ms");
            }
        }
        this.frames = List.copyOf(frames);

        int count = this.frames.size();
        this.timesMs = new long[count];
        this.positions = new CameraPoint[count];
        for (int index = 0; index < count; index++) {
            CameraFrame frame = this.frames.get(index);
            Location location = frame.getLocation();
            timesMs[index] = frame.getTimeMs();
            positions[index] = new CameraPoint(location.getX(), location.getY(), location.getZ());
        }
        this.tangents = tangents(splineTension);

        float[][] rotations = rateCappedRotations(maxTurnRateDegreesPerSecond);
        this.yawDegrees = rotations[0];
        this.pitchDegrees = rotations[1];
    }

    @Override
    public @NotNull NamespacedKey getNamespaceKey() {
        return ReplayComponentKeys.CAMERA_PATH;
    }

    @Override
    public @NotNull Component getName() {
        return ReplayComponentKeys.CAMERA_PATH_NAME;
    }

    @Override
    public @NotNull Component getDescription() {
        return ReplayComponentKeys.CAMERA_PATH_DESCRIPTION;
    }

    @Override
    public @NotNull List<CameraFrame> getFrames() {
        return frames;
    }

    @Override
    public long getDurationMs() {
        return timesMs[timesMs.length - 1];
    }

    @Override
    public @NotNull CameraPose poseAt(long playheadMs) {
        if (playheadMs <= timesMs[0] || timesMs.length == 1) {
            return poseOf(0);
        }
        int lastIndex = timesMs.length - 1;
        if (playheadMs >= timesMs[lastIndex]) {
            return poseOf(lastIndex);
        }

        int after = indexOfFirstAfter(playheadMs);
        int before = after - 1;
        long segmentMs = timesMs[after] - timesMs[before];
        double fraction = (playheadMs - timesMs[before]) / (double) segmentMs;

        CameraPoint position = hermite(before, after, fraction, segmentMs);
        float yaw = yawDegrees[before]
                + shortestYawDelta(yawDegrees[before], yawDegrees[after]) * (float) fraction;
        float pitch = pitchDegrees[before]
                + (pitchDegrees[after] - pitchDegrees[before]) * (float) fraction;
        return new CameraPoseImp(position.x(), position.y(), position.z(), yaw, pitch);
    }

    private @NotNull CameraPose poseOf(int index) {
        CameraPoint position = positions[index];
        return new CameraPoseImp(position.x(), position.y(), position.z(), yawDegrees[index], pitchDegrees[index]);
    }

    /**
     * The index of the first frame strictly after {@code playheadMs}. Only called once the edge
     * clamps have established {@code times[0] < playheadMs < times[last]}, which is what makes
     * both bounds of the search valid.
     */
    private int indexOfFirstAfter(long playheadMs) {
        int low = 0;                     // invariant: timesMs[low] <= playheadMs
        int high = timesMs.length - 1;   // invariant: timesMs[high] > playheadMs
        while (high - low > 1) {
            int mid = (low + high) >>> 1;
            if (timesMs[mid] <= playheadMs) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    /**
     * Per-frame tangent velocities for the spline: the finite difference across each frame's
     * neighbours, over their real time spacing, scaled down by the tension. One-sided at the ends.
     */
    private CameraPoint @NotNull [] tangents(double splineTension) {
        int count = positions.length;
        CameraPoint[] velocities = new CameraPoint[count];
        double scale = 1.0D - splineTension;
        for (int index = 0; index < count; index++) {
            if (count == 1) {
                velocities[index] = new CameraPoint(0.0D, 0.0D, 0.0D);
                continue;
            }
            int earlier = Math.max(0, index - 1);
            int later = Math.min(count - 1, index + 1);
            double spanMs = timesMs[later] - timesMs[earlier];
            velocities[index] = new CameraPoint(
                    scale * (positions[later].x() - positions[earlier].x()) / spanMs,
                    scale * (positions[later].y() - positions[earlier].y()) / spanMs,
                    scale * (positions[later].z() - positions[earlier].z()) / spanMs);
        }
        return velocities;
    }

    /** Cubic Hermite between two frames, tangents scaled to the segment's own duration. */
    private @NotNull CameraPoint hermite(int before, int after, double fraction, long segmentMs) {
        double f2 = fraction * fraction;
        double f3 = f2 * fraction;
        double h00 = 2.0D * f3 - 3.0D * f2 + 1.0D;
        double h10 = f3 - 2.0D * f2 + fraction;
        double h01 = -2.0D * f3 + 3.0D * f2;
        double h11 = f3 - f2;

        CameraPoint p0 = positions[before];
        CameraPoint p1 = positions[after];
        CameraPoint m0 = tangents[before];
        CameraPoint m1 = tangents[after];
        return new CameraPoint(
                h00 * p0.x() + h10 * m0.x() * segmentMs + h01 * p1.x() + h11 * m1.x() * segmentMs,
                h00 * p0.y() + h10 * m0.y() * segmentMs + h01 * p1.y() + h11 * m1.y() * segmentMs,
                h00 * p0.z() + h10 * m0.z() * segmentMs + h01 * p1.z() + h11 * m1.z() * segmentMs);
    }

    /**
     * Every frame's authored rotation: the ideal look from its position to its focus, then one
     * forward pass clamping each frame-to-frame turn to what the rate allows over that segment's
     * time. A frame whose focus sits on top of its camera has no direction to read, so it keeps
     * the previous frame's angles - a parked camera holds its aim.
     */
    private float @NotNull [][] rateCappedRotations(double maxTurnRateDegreesPerSecond) {
        int count = frames.size();
        float[] cappedYaw = new float[count];
        float[] cappedPitch = new float[count];
        float previousYaw = 0.0f;
        float previousPitch = 0.0f;
        for (int index = 0; index < count; index++) {
            CameraFrame frame = frames.get(index);
            Location focus = frame.getFocusLocation();
            CameraPoint position = positions[index];
            double dx = focus.getX() - position.x();
            double dy = focus.getY() - position.y();
            double dz = focus.getZ() - position.z();
            double horizontal = Math.sqrt(dx * dx + dz * dz);

            float idealYaw;
            float idealPitch;
            if (horizontal < 1.0E-9D && Math.abs(dy) < 1.0E-9D) {
                idealYaw = previousYaw;
                idealPitch = previousPitch;
            } else {
                // Minecraft's conventions: yaw 0 faces +Z and grows clockwise, pitch is negative
                // looking up and positive looking down.
                idealYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                idealPitch = (float) Math.toDegrees(-Math.atan2(dy, horizontal));
            }

            if (index == 0) {
                cappedYaw[0] = idealYaw;
                cappedPitch[0] = idealPitch;
            } else {
                float budget = (float) (maxTurnRateDegreesPerSecond
                        * (timesMs[index] - timesMs[index - 1]) / 1_000.0D);
                cappedYaw[index] = cappedYaw[index - 1]
                        + clamp(shortestYawDelta(cappedYaw[index - 1], idealYaw), budget);
                cappedPitch[index] = cappedPitch[index - 1]
                        + clamp(idealPitch - cappedPitch[index - 1], budget);
            }
            previousYaw = cappedYaw[index];
            previousPitch = cappedPitch[index];
        }
        return new float[][]{cappedYaw, cappedPitch};
    }

    private static float clamp(float value, float bound) {
        return Math.max(-bound, Math.min(bound, value));
    }

    /**
     * Yaw takes the shortest way round the circle: 170 to -170 is a 20-degree turn through 180,
     * not a 340-degree spin through 0. The result is left unnormalized; the client wraps.
     */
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
