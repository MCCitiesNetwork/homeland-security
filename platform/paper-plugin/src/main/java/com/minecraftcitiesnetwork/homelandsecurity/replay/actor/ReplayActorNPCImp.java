package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.bukkit.plugin.Plugin;
import com.github.retrooper.packetevents.PacketEventsAPI;
import java.util.function.Supplier;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketFanout;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketNPCFactory;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketNPCImp;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PlayerSnapshot;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Map;

/**
 * The packet NPC behind a replay actor: a standing player clone that walks a recorded track.
 * <p>
 * It is shown only to the replay's viewers: nothing registers it with the {@code NPCManager}, whose
 * display listener would show a registered NPC to any player whose chunk loads. It spawns upright
 * wherever the playhead has walked it, so a mid-replay joiner sees the scene as it is now, not as it
 * began.
 * <p>
 * The current location is mutable ({@code NPCImp.location} is final) and is advanced by the bulk
 * movement methods, exactly once per tick however many viewers are watching.
 */
public class ReplayActorNPCImp extends PacketNPCImp {

    /** Where the playhead has the actor right now; every spawn and move reads and advances it. */
    private @NotNull Location currentLocation;

    public ReplayActorNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NotNull Plugin plugin,
            @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI) {
        super(playerSnapshot, plugin, packetEventsAPI);
        this.currentLocation = playerSnapshot.location().clone();
    }

    /**
     * The playhead position, not the snapshot's - a mid-replay joiner must spawn the actor where
     * the timeline has walked it, not where it started.
     */
    @Override
    public @NotNull Location location() {
        return currentLocation.clone();
    }

    /** Repositions the actor without packets - the caller renders the move itself. */
    public void setCurrentLocation(@NotNull Location location) {
        this.currentLocation = location.clone();
    }

    /**
     * Renders the actor standing at its current location for one viewer: info-add, spawn, initial
     * metadata, snapshot equipment, head yaw, then the info-unlist.
     */
    @Override
    public void spawn(@NotNull Player player) {
        var packetEvents = packetEvents();

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInfoPacket(profile(), true));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createSpawnPacket(entityId(), profile(), currentLocation));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInitialMetadataPacket(entityId()));

        Map<EquipmentSlot, ItemStack> equipment = playerSnapshot().equipment();
        if (!equipment.isEmpty()) {
            packetEvents.getPlayerManager().sendPacket(player,
                    PacketNPCFactory.createEquipmentPacket(entityId(), equipment));
        }

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createHeadYawPacket(entityId(), currentLocation.getYaw()));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInfoPacket(profile(), false));

        viewers.add(player.getUniqueId());
    }

    /** Teleport for a single viewer, keeping the shared current location on the destination. */
    @Override
    public void teleport(@NotNull Player player, @NotNull Location newLocation) {
        super.teleport(player, newLocation);
        this.currentLocation = newLocation.clone();
    }

    /**
     * Walks the actor for every viewer at once: one move-and-rotation packet, one head-yaw packet,
     * and the current location advanced exactly once. The per-viewer
     * {@link #moveRelative(Player, double, double, double, float, float)} cannot be looped for
     * this - each call would advance the shared position again.
     */
    public void moveRelativeAll(
            @NotNull Collection<Player> onlineViewers,
            double deltaX, double deltaY, double deltaZ,
            float yaw, float pitch
    ) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createRelativeMoveAndRotationPacket(entityId(), deltaX, deltaY, deltaZ, yaw, pitch, true));
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createHeadYawPacket(entityId(), yaw));

        currentLocation.add(deltaX, deltaY, deltaZ);
        currentLocation.setYaw(yaw);
        currentLocation.setPitch(pitch);
    }

    /** Snaps the actor to a location for every viewer at once, head included. */
    public void teleportAll(@NotNull Collection<Player> onlineViewers, @NotNull Location destination) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createTeleportPacket(entityId(), destination));
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createHeadYawPacket(entityId(), destination.getYaw()));

        this.currentLocation = destination.clone();
    }

    /**
     * Rotates the actor on the spot for every viewer at once - body and head together, position
     * untouched. The walking update carries rotation itself; this is for the tick where only the
     * look changes, such as an authored facing taking over while the actor stands still.
     */
    public void setRotationAll(@NotNull Collection<Player> onlineViewers, float yaw, float pitch) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createRotationPacket(entityId(), yaw, pitch, true));
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createHeadYawPacket(entityId(), yaw));

        currentLocation.setYaw(yaw);
        currentLocation.setPitch(pitch);
    }

    /** Applies equipment for every viewer at once. */
    public void setEquipmentAll(@NotNull Collection<Player> onlineViewers, @NotNull Map<EquipmentSlot, ItemStack> equipment) {
        if (equipment.isEmpty()) {
            return;
        }
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createEquipmentPacket(entityId(), equipment));
    }

    /** Swings the main arm for every viewer at once. */
    public void swingMainArmAll(@NotNull Collection<Player> onlineViewers) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createAnimationPacket(entityId(),
                        WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_MAIN_ARM));
    }

    /**
     * Raises or lowers the held item in use for every viewer at once - the drawn bow before a
     * shot. Pure metadata; the caller tracks the state and sends only changes.
     */
    public void setDrawingWeaponAll(@NotNull Collection<Player> onlineViewers, boolean drawing) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createHandStateMetadataPacket(entityId(), drawing));
    }

    /**
     * Flashes the actor red for every viewer at once. Rides the damage-event packet, not the
     * entity-animation HURT id - modern clients dropped that id from the protocol in 1.19.4, so
     * the old animation packet arrived and did nothing (see
     * {@link PacketNPCFactory#createDamageEventPacket(int)}).
     */
    public void playDamageFlashAll(@NotNull Collection<Player> onlineViewers) {
        PacketFanout.send(packetEvents(), onlineViewers,
                PacketNPCFactory.createDamageEventPacket(entityId()));
    }
}
