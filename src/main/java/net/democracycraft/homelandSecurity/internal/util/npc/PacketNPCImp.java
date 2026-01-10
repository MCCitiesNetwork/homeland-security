package net.democracycraft.homelandSecurity.internal.util.npc;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class PacketNPCImp implements PacketNPC {

    private final int entityId;
    private final UserProfile profile;

    private final Location location;
    private final HomelandSecurity plugin;

    private final PacketEventsAPI<?> packetEvents;

    public PacketNPCImp(HomelandSecurity plugin, String name, Location location) {
        this.plugin = plugin;
        this.location = location;
        this.packetEvents = plugin.getPacketEventsAPI();

        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        UUID uuid = UUID.randomUUID();
        this.profile = new UserProfile(uuid, name);
    }

    public PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot) {
        this.plugin = HomelandSecurity.getInstance();
        this.location = playerSnapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        this.profile = new UserProfile(UUID.randomUUID(), playerSnapshot.profile().getName());

        this.profile.setTextureProperties(playerSnapshot.profile().getTextureProperties());
    }

    public PacketNPCImp(@NotNull Player player) {
        PlayerSnapshot snapshot = PlayerSnapshot.extractFromPlayer(player, false);

        this.plugin = HomelandSecurity.getInstance();
        this.location = snapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        this.profile = new UserProfile(UUID.randomUUID(), snapshot.profile().getName());

        this.profile.setTextureProperties(snapshot.profile().getTextureProperties());
    }

    public PacketNPCImp(String name, Location location){
        this.plugin = HomelandSecurity.getInstance();
        this.location = location;
        this.packetEvents = plugin.getPacketEventsAPI();

        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        UUID uuid = UUID.randomUUID();
        this.profile = new UserProfile(uuid, name);
    }

    @Override
    public void spawn(Player player) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInfoPacket(profile, true));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createSpawnPacket(entityId, profile, location));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInitialMetadataPacket(entityId));

        float headYaw = location.getYaw();
        WrapperPlayServerEntityHeadLook headPacket = new WrapperPlayServerEntityHeadLook(entityId, headYaw);
        packetEvents.getPlayerManager().sendPacket(player, headPacket);
    }

    @Override
    public void despawn(Player player) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createDestroyPacket(entityId));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createRemoveInfoPacket(profile.getUUID()));
    }

    @Override
    public void setPose(Player player, EntityPose pose) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createPoseMetadataPacket(entityId, pose));
    }

    @Override
    public void teleport(Player player, Location newLocation) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createTeleportPacket(entityId, newLocation));
    }

    @Override
    public void setEquipment(Player player, Map<EquipmentSlot, ItemStack> equipment) {
        if (equipment == null || equipment.isEmpty()) return;
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createEquipmentPacket(entityId, equipment));
    }
}