package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCamera;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * The {@link CameraViewerPort} against the live server.
 * <p>
 * Teleports go through {@link PluginTeleport} deliberately: the replay's escape listener cancels
 * every teleport a viewer did not earn, and the ride is twenty of the plugin's own per second -
 * without the pass, the very first camera frame would be refused as an escape attempt.
 * <p>
 * The client camera is a packet, not server state. {@code WrapperPlayServerCamera} names the entity
 * the client should watch through - a packet NPC's id works exactly like a real one's, which is the
 * whole trick of spectating an actor - and naming the player's own entity id is how the camera
 * comes home, because the server never knew it had left.
 */
public final class BukkitCameraViewerPort implements CameraViewerPort {

    private final @NotNull HomelandSecurity plugin;

    public BukkitCameraViewerPort(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Location locationOf(@NotNull Player viewer) {
        return viewer.getLocation();
    }

    @Override
    public @NotNull GameMode gameModeOf(@NotNull Player viewer) {
        return viewer.getGameMode();
    }

    @Override
    public void setGameMode(@NotNull Player viewer, @NotNull GameMode gameMode) {
        viewer.setGameMode(gameMode);
    }

    @Override
    public void teleport(@NotNull Player viewer, @NotNull Location destination) {
        PluginTeleport.perform(viewer, destination);
    }

    @Override
    public void watchThroughEntity(@NotNull Player viewer, int entityId) {
        plugin.getPacketEventsAPI().getPlayerManager()
                .sendPacket(viewer, new WrapperPlayServerCamera(entityId));
    }

    @Override
    public void watchThroughSelf(@NotNull Player viewer) {
        plugin.getPacketEventsAPI().getPlayerManager()
                .sendPacket(viewer, new WrapperPlayServerCamera(viewer.getEntityId()));
    }

    @Override
    public void notifySpectateEnded(@NotNull Player viewer) {
        Messages.send(viewer, MessageKeys.REPLAY_CAMERA_SPECTATE_ENDED);
    }
}
