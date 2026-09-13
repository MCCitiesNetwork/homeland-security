package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Everything the camera controller does <em>to</em> a player, behind one seam.
 * <p>
 * The controller's decisions - who rides this tick, which pose applies, when a spectate must end -
 * are pure bookkeeping over the path and the seats, and they deserve tests that run without a
 * server. Every world-facing effect of those decisions goes through here instead:
 * {@link BukkitCameraViewerPort} performs them against the live server, and a test scripts a
 * recording fake and asserts on what was asked of it.
 */
public interface CameraViewerPort {

    /** Where the player actually stands right now - what freecam reads into their camera. */
    @NotNull Location locationOf(@NotNull Player viewer);

    @NotNull GameMode gameModeOf(@NotNull Player viewer);

    void setGameMode(@NotNull Player viewer, @NotNull GameMode gameMode);

    /**
     * Moves the player as this plugin, carrying the pass through the replay teleport block - a
     * camera ride is twenty teleports a second, and every one of them is the plugin's own.
     */
    void teleport(@NotNull Player viewer, @NotNull Location destination);

    /** Locks the viewer's client camera to the given entity - watching through an actor's eyes. */
    void watchThroughEntity(@NotNull Player viewer, int entityId);

    /** Hands the viewer's client camera back to their own body. */
    void watchThroughSelf(@NotNull Player viewer);

    /**
     * Tells the viewer the actor they were watching left the stage and they are back on the ride.
     * The controller decides <em>when</em> that happened; how it is worded is the port's business.
     */
    void notifySpectateEnded(@NotNull Player viewer);
}
