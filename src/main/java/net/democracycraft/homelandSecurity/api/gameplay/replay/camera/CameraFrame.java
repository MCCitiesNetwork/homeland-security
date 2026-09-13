package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayScriptComponent;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

/**
 * One authored moment of a {@link CameraPath}: where the camera stands at one playhead time, and
 * what it is watching from there.
 * <p>
 * Unlike the actor keyframes - thousands per timeline, answering their name from shared constants -
 * a path holds a modest roll of frames and each one is worth describing individually: its
 * description names the moment's facts, who is being watched and from where, so a debug screen or a
 * log can narrate the shot list without recomputing it.
 */
public interface CameraFrame extends ReplayScriptComponent {

    /** Where the camera stands at this frame. */
    @NotNull Location getLocation();

    /** When this frame is reached, in replay-clock milliseconds. */
    long getTimeMs();

    /**
     * What the camera watches at this frame. The planner has already vouched for the sight line:
     * a frame is only authored where its focus is visible from its location.
     */
    @NotNull Location getFocusLocation();
}
