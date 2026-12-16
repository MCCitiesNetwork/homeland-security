package com.minecraftcitiesnetwork.homelandsecurity.replay.camera;

import java.util.function.Supplier;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCamera;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;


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

    private final @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI;

    public BukkitCameraViewerPort(@NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI) {
        this.packetEventsAPI = packetEventsAPI;
    }

    @Override
    public @NotNull Location locationOf(@NotNull Player viewer) {
        return Positions.of(viewer);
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
        packetEventsAPI.get().getPlayerManager()
                .sendPacket(viewer, new WrapperPlayServerCamera(entityId));
    }

    @Override
    public void watchThroughSelf(@NotNull Player viewer) {
        packetEventsAPI.get().getPlayerManager()
                .sendPacket(viewer, new WrapperPlayServerCamera(viewer.getEntityId()));
    }

    @Override
    public void notifySpectateEnded(@NotNull Player viewer) {
        Messages.send(viewer, MessageKeys.REPLAY_CAMERA_SPECTATE_ENDED);
    }
}
