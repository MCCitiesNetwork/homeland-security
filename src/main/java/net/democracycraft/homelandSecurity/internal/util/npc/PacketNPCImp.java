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
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class PacketNPCImp extends NPCImp implements PacketNPC  {

    private final int entityId;
    private final UserProfile profile;

    private final Location location;

    private final PacketEventsAPI<?> packetEvents;

    public PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NonNull HomelandSecurity plugin) {
        super(plugin);
        this.location = playerSnapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        this.profile = new UserProfile(UUID.randomUUID(), playerSnapshot.profile().getName());

        this.profile.setTextureProperties(playerSnapshot.profile().getTextureProperties());

        plugin.getNPCManager().addNPC(this);
    }

    public PacketNPCImp(@NotNull Player player, @NonNull HomelandSecurity plugin) {
        super(plugin);
        PlayerSnapshot snapshot = PlayerSnapshot.extractFromPlayer(player, false);

        this.location = snapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        this.profile = new UserProfile(UUID.randomUUID(), snapshot.profile().getName());

        this.profile.setTextureProperties(snapshot.profile().getTextureProperties());

        plugin.getNPCManager().addNPC(this);
    }

    @Override
    public UUID getUniqueIdentifier() {
        return profile.getUUID();
    }

    @Override
    public void spawn(@NotNull Player player) {

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInfoPacket(profile, true));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createSpawnPacket(entityId, profile, location));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInitialMetadataPacket(entityId));
        setHeadRotation(player, location);

        float headYaw = location.getYaw();

        WrapperPlayServerEntityHeadLook headPacket = new WrapperPlayServerEntityHeadLook(entityId, headYaw);
        packetEvents.getPlayerManager().sendPacket(player, headPacket);

        if(isBlockBehind(location,1)){
            setPose(player, EntityPose.SWIMMING);
        }else{
            setPose(player, EntityPose.SLEEPING);
        }
    }

    private boolean isBlockBehind(@NonNull Location loc, int distance) {
        Location checkLocation = loc.clone().toCenterLocation();
        checkLocation.setPitch(0);
        Vector reverseDir = checkLocation.getDirection().normalize().multiply(-distance);
        checkLocation.add(reverseDir);

        return !checkLocation.getBlock().isPassable();
    }

    @Override
    public void despawn(@NotNull Player player) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createDestroyPacket(entityId));

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createRemoveInfoPacket(profile.getUUID()));
    }

    @Override
    public void destroy() {
        plugin.getNPCManager().removeNPC(this);

        // should go away by garbage collection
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

    @Override
    public void setHeadRotation(@NonNull Player player, @NonNull Location location) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createHeadLookPacket(entityId, location));
    }

    @Override
    public int getEntityId() {
        return entityId;
    }

}