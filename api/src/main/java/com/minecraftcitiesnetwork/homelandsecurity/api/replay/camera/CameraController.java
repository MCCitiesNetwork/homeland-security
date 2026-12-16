package com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Drives cameras along a {@link CameraPath} in step with a replay's playhead.
 * <p>
 * A stage component like the cameras it manages: {@link #showTo} puts a viewer behind a camera -
 * their own {@link OwnedCamera}, their state parked for the way back - and {@link #hideFrom} hands
 * them their body back. The controller owns everything between those two calls: the per-tick ride
 * along the path, the freecam escape, the snap back to the ride, and watching the world through an
 * actor's eyes.
 * <p>
 * Per viewer throughout, because the ride is shared but the seat is not: every viewer's camera sits
 * at the same path pose unless that viewer has flown off in freecam or is spectating an actor.
 */
public interface CameraController extends ReplayStageComponent {

    /** The precalculated ride every camera follows. */
    @NotNull CameraPath path();

    /**
     * Advances every non-freecam, non-spectating camera to the path's pose for this playhead time,
     * and keeps freecam cameras' state honest with where their players actually flew. Called by the
     * replay's render tick, at whatever speed and direction the playhead moves.
     */
    void tick(long playheadMs);

    /** This viewer's camera, present while the controller is shown to them. */
    @NotNull Optional<OwnedCamera<UUID>> getCamera(@NotNull UUID viewerUniqueIdentifier);

    /**
     * Whether this viewer has left the ride to fly the camera themselves. A freecam camera still
     * tracks its player's position - the object never stops knowing where the shot is - and the
     * ride carries on without them until {@link #lockToPath} snaps them back onto it.
     */
    boolean isFreecam(@NotNull UUID viewerUniqueIdentifier);

    /** Releases this viewer's camera from the path, handing them flight control. */
    void freecam(@NotNull Player viewer);

    /** Snaps this viewer's camera back onto the path, at the pose the ride is at right now. */
    void lockToPath(@NotNull Player viewer);

    /**
     * Puts this viewer behind an actor's eyes instead of the path camera. Spectating survives the
     * actor moving - it is the client following the actor's entity - and ends on its own if the
     * actor leaves the stage.
     */
    void spectate(@NotNull Player viewer, @NotNull UUID actorUniqueIdentifier);

    /** Puts this viewer back on the path camera, whatever they were watching. */
    void stopSpectating(@NotNull Player viewer);

    /** The actor this viewer is watching through, empty when they are riding the path. */
    @NotNull Optional<UUID> getSpectatedActor(@NotNull UUID viewerUniqueIdentifier);
}
