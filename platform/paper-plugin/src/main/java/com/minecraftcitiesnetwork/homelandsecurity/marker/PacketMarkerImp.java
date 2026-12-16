package com.minecraftcitiesnetwork.homelandsecurity.marker;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.minecraftcitiesnetwork.homelandsecurity.api.marker.MarkerAnchor;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketNPCFactory;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A marker rendered as a per-viewer text-display packet entity. Nothing exists server-side: each
 * viewer gets a spawn, a metadata packet carrying the text and transform, and - for an entity
 * anchor - a set-passengers packet mounting the display on its entity.
 * <p>
 * The passenger mount is the point of the design: the client moves passengers with their vehicle,
 * so the marker follows every movement packet exactly, with no per-tick traffic and no drift -
 * moving a free-floating display alongside its entity by hand desyncs visibly. The cost is that
 * {@code SET_PASSENGERS} replaces the vehicle's whole passenger list per client (see
 * {@link PacketNPCFactory#createSetPassengersPacket(int, int[])}), so <b>at most one marker may
 * ride one vehicle</b>. A caller that wants several annotations on one entity bakes them into one
 * marker's content as separate lines - which is exactly what the murder replay's coordinator
 * does - rather than stacking displays.
 * <p>
 * The vertical lift rides the display's translation metadata, applied client-side on top of the
 * ride (or point) position, so it survives every vehicle movement untouched.
 */
public class PacketMarkerImp extends MarkerImp {

    private final @NotNull Plugin plugin;

    private final @NotNull PacketEventsAPI<?> packetEvents;

    /** Same id range as the packet NPCs ({@code PacketNPCImp}), far above real entity ids. */
    private final int entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

    private final @NotNull UUID displayUniqueIdentifier = UUID.randomUUID();

    private final double verticalOffsetBlocks;

    public PacketMarkerImp(
            @NotNull Plugin plugin, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI,
            @NotNull Component content,
            double scale,
            double verticalOffsetBlocks,
            @NotNull MarkerAnchor anchor
    ) {
        super(content, scale, anchor);
        this.plugin = plugin;
        this.packetEvents = packetEventsAPI.get();
        this.verticalOffsetBlocks = verticalOffsetBlocks;
    }

    @Override
    protected void render(@NotNull Player viewer) {
        packetEvents.getPlayerManager().sendPacket(viewer,
                PacketNPCFactory.createTextDisplaySpawnPacket(entityId, displayUniqueIdentifier, spawnLocation(viewer)));
        packetEvents.getPlayerManager().sendPacket(viewer, contentMetadataPacket());
        if (anchor().isEntity()) {
            packetEvents.getPlayerManager().sendPacket(viewer,
                    PacketNPCFactory.createSetPassengersPacket(anchor().entityId(), new int[]{entityId}));
        }
    }

    /**
     * Where the display is born. A point anchor is its own answer. For an entity anchor the mount
     * packet in the same flush snaps the display onto its vehicle before anything renders, so the
     * spawn position never appears on screen - the viewer's own position is used anyway, so that
     * if the vehicle is somehow unknown to this client the stray label at least sits where the
     * bug happened instead of at the world origin.
     */
    private @NotNull Location spawnLocation(@NotNull Player viewer) {
        MarkerAnchor anchor = anchor();
        return anchor.isEntity() ? Positions.of(viewer) : anchor.location();
    }

    @Override
    protected void derender(@NotNull Player viewer) {
        packetEvents.getPlayerManager().sendPacket(viewer,
                PacketNPCFactory.createDestroyPacket(entityId));
    }

    @Override
    protected void rerenderContent() {
        // One metadata resend per viewer; the mount and the spawn are untouched, so the text
        // swap is seamless - no flicker, no re-ride.
        WrapperPlayServerEntityMetadata metadata = contentMetadataPacket();
        for (UUID viewerUniqueIdentifier : viewers()) {
            resolveOnlineViewer(viewerUniqueIdentifier)
                    .ifPresent(viewer -> packetEvents.getPlayerManager().sendPacket(viewer, metadata));
        }
    }

    private @NotNull WrapperPlayServerEntityMetadata contentMetadataPacket() {
        return PacketNPCFactory.createTextDisplayMetadataPacket(
                entityId, content(), (float) scale(), (float) verticalOffsetBlocks);
    }

    @Override
    protected @NotNull Optional<Player> resolveOnlineViewer(@NotNull UUID viewerUniqueIdentifier) {
        return Optional.ofNullable(plugin.getServer().getPlayer(viewerUniqueIdentifier)).filter(Player::isOnline);
    }
}
