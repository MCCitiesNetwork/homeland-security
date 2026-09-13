package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The whole camera ride of a replay, precalculated: an ordered roll of {@link CameraFrame}s over
 * the replay clock, and the smooth pose between any two of them.
 * <p>
 * Precalculated on purpose. The ride must be the same wherever the playhead is dragged - reverse,
 * speed changes, a freecam that ends with {@code lockcam} snapping back to <em>the point the ride
 * is at right now</em> - and only a script the whole replay shares can promise that. A camera
 * steered live would have no answer for "where would you be at 41 seconds".
 * <p>
 * {@link #poseAt} owes the caller smoothness: position along curved interpolation between frames,
 * never straight teleports between shots, and rotation eased toward each frame's focus rather than
 * snapped - when the watched target changes, the turn happens over time.
 */
public interface CameraPath extends ReplayScriptComponent {

    /** The authored frames, ascending by time, never empty. */
    @NotNull List<CameraFrame> getFrames();

    /** The pose at any playhead time, clamped to the first and last frame outside the range. */
    @NotNull CameraPose poseAt(long playheadMs);

    /** The last frame's time: how long the ride is on the replay clock. */
    long getDurationMs();
}
