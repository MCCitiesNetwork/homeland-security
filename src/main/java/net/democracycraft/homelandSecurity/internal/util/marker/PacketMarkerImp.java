package net.democracycraft.homelandSecurity.internal.util.marker;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.marker.MarkerAnchor;
import net.democracycraft.homelandSecurity.internal.util.npc.PacketNPCFactory;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private final @NotNull HomelandSecurity plugin;

    private final @NotNull PacketEventsAPI<?> packetEvents;

    /** Same id range as the packet NPCs ({@code PacketNPCImp}), far above real entity ids. */
    private final int entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

    private final @NotNull UUID displayUniqueIdentifier = UUID.randomUUID();

    private final double verticalOffsetBlocks;

    public PacketMarkerImp(
            @NotNull HomelandSecurity plugin,
            @NotNull Component content,
            double scale,
            double verticalOffsetBlocks,
            @NotNull MarkerAnchor anchor
    ) {
        super(content, scale, anchor);
        this.plugin = plugin;
        this.packetEvents = plugin.getPacketEventsAPI();
        this.verticalOffsetBlocks = verticalOffsetBlocks;
    }

    @Override
    protected void render(@NotNull Player viewer) {
        packetEvents.getPlayerManager().sendPacket(viewer,
                PacketNPCFactory.createTextDisplaySpawnPacket(entityId, displayUniqueIdentifier, spawnLocation(viewer)));
        packetEvents.getPlayerManager().sendPacket(viewer, contentMetadataPacket());
        if (getAnchor().isEntity()) {
            packetEvents.getPlayerManager().sendPacket(viewer,
                    PacketNPCFactory.createSetPassengersPacket(getAnchor().getEntityId(), new int[]{entityId}));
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
        MarkerAnchor anchor = getAnchor();
        return anchor.isEntity() ? viewer.getLocation() : anchor.getLocation();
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
        for (UUID viewerUniqueIdentifier : getViewers()) {
            Player viewer = resolveOnlineViewer(viewerUniqueIdentifier);
            if (viewer != null) {
                packetEvents.getPlayerManager().sendPacket(viewer, metadata);
            }
        }
    }

    private @NotNull WrapperPlayServerEntityMetadata contentMetadataPacket() {
        return PacketNPCFactory.createTextDisplayMetadataPacket(
                entityId, getContent(), (float) getScale(), (float) verticalOffsetBlocks);
    }

    @Override
    protected @Nullable Player resolveOnlineViewer(@NotNull UUID viewerUniqueIdentifier) {
        Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
        return viewer != null && viewer.isOnline() ? viewer : null;
    }
}
