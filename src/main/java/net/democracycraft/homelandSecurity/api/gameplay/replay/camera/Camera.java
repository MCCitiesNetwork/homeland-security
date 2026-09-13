package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayStageComponent;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

/**
 * A viewpoint into a replay: somewhere in the world, looking at something.
 * <p>
 * Deliberately owner-free. A camera is a position and a focus, and nothing about either needs a
 * player: a future cinematic export, a fixed security-camera angle, or a test harness can hold one
 * with nobody behind it. Whoever it films <em>for</em> is {@link OwnedCamera}'s concern.
 * <p>
 * The two locations are the camera's whole state, and they move constantly - a controller writes
 * them every render tick, and freecam writes them from wherever the player flew. Reads answer the
 * latest write; a camera has no history of its own, that is the {@link CameraPath}'s job.
 */
public interface Camera extends ReplayStageComponent {

    /** Where the camera currently sits. */
    @NotNull Location getLocation();

    void setLocation(@NotNull Location location);

    /**
     * What the camera is currently looking at. Kept separate from the resulting yaw and pitch
     * because the focus is the <em>intent</em> - "watch the next attacker" - and the rotation is
     * derived from it, smoothed over time, so the two legitimately disagree mid-transition.
     */
    @NotNull Location getFocusLocation();

    void setFocusLocation(@NotNull Location focusLocation);
}
