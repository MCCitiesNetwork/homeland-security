package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.Skins;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * A player clone made of packets alone, shown to each viewer it is spawned to. It is never
 * registered with the {@code NPCManager}, so no chunk load shows it to anybody else; how it spawns
 * is the subclass's.
 */
public abstract class PacketNPCImp extends NPCImp implements PacketNPC {

    private final int entityId;
    private final @NotNull UserProfile profile;

    private final @NotNull PacketEventsAPI<?> packetEvents;

    private final @NotNull PlayerSnapshot playerSnapshot;

    protected PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NotNull Plugin plugin,
            @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI) {
        super(plugin, playerSnapshot.location());
        this.packetEvents = packetEventsAPI.get();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);
        this.playerSnapshot = playerSnapshot;
        this.profile = new UserProfile(UUID.randomUUID(), playerSnapshot.profile().getName());

        this.profile.setTextureProperties(playerSnapshot.profile().getTextureProperties());
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return profile.getUUID();
    }

    @Override
    public void despawn(@NotNull Player player) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createDestroyPacket(entityId));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createRemoveInfoPacket(profile.getUUID()));

        viewers.remove(player.getUniqueId());
    }

    @Override
    public void destroy() {
        // Snapshot: despawn(player) removes from viewers while we iterate
        for (UUID viewer : List.copyOf(viewers)) {
            Player player = plugin.getServer().getPlayer(viewer);
            if (player != null && player.isOnline()) {
                despawn(player);
            }
        }
        viewers.clear();
    }

    @Override
    public void setPose(@NotNull Player player, @NotNull EntityPose pose) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createPoseMetadataPacket(entityId, pose));
    }

    @Override
    public void teleport(@NotNull Player player, @NotNull Location newLocation) {

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createTeleportPacket(entityId, newLocation));
    }


    @Override
    public void setEquipment(@NotNull Player player, @NotNull Map<EquipmentSlot, ItemStack> equipment) {
        if (equipment.isEmpty()) return;
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createEquipmentPacket(entityId, equipment));
    }

    @Override
    public void setHeadRotation(@NotNull Player player, @NotNull Location location) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createHeadLookPacket(entityId, location));
    }

    @Override
    public void swingMainArm(@NotNull Player player) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createAnimationPacket(entityId,
                        WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_MAIN_ARM));
    }

    @Override
    public void playHurtAnimation(@NotNull Player player) {
        // The entity-animation HURT id is dead on modern clients (removed from the protocol in
        // 1.19.4); the damage-event packet is what actually flashes the entity red.
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createDamageEventPacket(entityId));
    }

    @Override
    public void setRotation(@NotNull Player player, float yaw, float pitch) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createRotationPacket(entityId, yaw, pitch, true));
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createHeadYawPacket(entityId, yaw));
    }

    @Override
    public void moveRelative(@NotNull Player player, double deltaX, double deltaY, double deltaZ, float yaw, float pitch) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createRelativeMoveAndRotationPacket(entityId, deltaX, deltaY, deltaZ, yaw, pitch, true));
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createHeadYawPacket(entityId, yaw));
    }

    @Override
    public int entityId() {
        return entityId;
    }

    @Override
    public @NotNull ProfileProperty skin() {
        return Skins.of(profile).orElseThrow(() -> new IllegalStateException("Profile has no skin textures!"));
    }

    /** The player as they were when the NPC was made: their place, profile and equipment. */
    protected @NotNull PlayerSnapshot playerSnapshot() {
        return playerSnapshot;
    }

    /** The tab-list profile this NPC renders under - its own random UUID, the portrayed player's name and skin. */
    protected @NotNull UserProfile profile() {
        return profile;
    }

    protected @NotNull PacketEventsAPI<?> packetEvents() {
        return packetEvents;
    }
}