package com.minecraftcitiesnetwork.homelandsecurity.scene.border;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerInitializeWorldBorder;
import com.github.retrooper.packetevents.PacketEventsAPI;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

public class SceneBorder {

    private final @NotNull BoundingBox boundingBox;

    private final double borderDiameter;

    private final @NotNull Supplier<PacketEventsAPI<?>> packetEvents;

    private static final int MAX_WORLD_BORDER_SIZE = 29_999_984;

    public SceneBorder(@NotNull BoundingBox boundingBox, @NotNull Supplier<PacketEventsAPI<?>> packetEvents) {
        this.boundingBox = boundingBox;
        this.packetEvents = packetEvents;
        this.borderDiameter = Math.max(boundingBox.getWidthX(), boundingBox.getWidthZ());
    }

    public @NotNull BoundingBox boundingBox() {
        return boundingBox;
    }

    public void showToPlayer(@NotNull Player player) {
        WrapperPlayServerInitializeWorldBorder borderPacket = fakePacket();

        packetEvents.get().getPlayerManager().sendPacket(player, borderPacket);
    }

    public void hideFromPlayer(@NotNull Player player) {

        WrapperPlayServerInitializeWorldBorder borderPacket = getResetPacket(player.getWorld());

        packetEvents.get().getPlayerManager().sendPacket(player, borderPacket);
    }

    // getWarningTime() is deprecated in the newer paper-api this compiles against, but its replacement
    // getWarningTimeTicks() does not exist on the 1.21.8 server the plugin runs on. Switching would
    // throw NoSuchMethodError there.
    @SuppressWarnings("removal")
    @Contract("_ -> new")
    private @NotNull WrapperPlayServerInitializeWorldBorder getResetPacket(@NotNull World world) {
        WorldBorder worldBorder = world.getWorldBorder();
        Location worldBorderCenter = worldBorder.getCenter();

        int worldBorderMaxSize = (int) worldBorder.getMaxSize();
        worldBorderMaxSize = Math.min(worldBorderMaxSize, MAX_WORLD_BORDER_SIZE); // mcs vanilla limit, if higher, client errors might occur

        return new WrapperPlayServerInitializeWorldBorder(
                worldBorderCenter.x(),
                worldBorderCenter.z(),
                worldBorder.getSize(),
                worldBorder.getSize(),
                0, // speed
                worldBorderMaxSize, // tp boundary
                worldBorder.getWarningDistance(),
                worldBorder.getWarningTime()
        );
    }

    @Contract(" -> new")
    private @NotNull WrapperPlayServerInitializeWorldBorder fakePacket() {
        return new WrapperPlayServerInitializeWorldBorder(
                boundingBox.getCenterX(),
                boundingBox.getCenterZ(),
                borderDiameter,
                borderDiameter - 0.2, // simulate shrinking for red color
                20_000_000L, // not effective shirking
                MAX_WORLD_BORDER_SIZE, // tp boundary
                3, // warning blocks
                0 // warning speed
        );
    }

}
