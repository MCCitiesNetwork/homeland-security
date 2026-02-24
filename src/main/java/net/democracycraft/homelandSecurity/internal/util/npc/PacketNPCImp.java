package net.democracycraft.homelandSecurity.internal.util.npc;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class PacketNPCImp extends NPCImp implements PacketNPC  {

    private final int entityId;
    private final UserProfile profile;

    private final Location location;

    private final PacketEventsAPI<?> packetEvents;

    private final List<UUID> viewers = new ArrayList<>();

    private final PlayerSnapshot playerSnapshot;


    public PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NonNull HomelandSecurity plugin) {
        super(plugin, playerSnapshot.location());
        this.location = playerSnapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);
        this.playerSnapshot = playerSnapshot;
        this.profile = new UserProfile(UUID.randomUUID(), playerSnapshot.profile().getName());

        this.profile.setTextureProperties(playerSnapshot.profile().getTextureProperties());

        plugin.getNPCManager().addNPC(this);
    }

    public PacketNPCImp(@NotNull Player player, @NonNull HomelandSecurity plugin) {
        super(plugin, player.getLocation());
        PlayerSnapshot snapshot = PlayerSnapshot.extractFromPlayer(player, false);
        this.playerSnapshot = snapshot;
        this.location = snapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);

        this.profile = new UserProfile(UUID.randomUUID(), snapshot.profile().getName());

        this.profile.setTextureProperties(snapshot.profile().getTextureProperties());

        plugin.getNPCManager().addNPC(this);
    }

    @Override
    public @NonNull UUID getUniqueIdentifier() {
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

        if(isBlockBehind(location,2)){
            setPose(player, EntityPose.SWIMMING);
        }else{
            setPose(player, EntityPose.SLEEPING);
        }
        viewers.add(player.getUniqueId());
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

        viewers.remove(player.getUniqueId());
    }

    @Override
    public void destroy() {
        for (UUID viewer : viewers) {
            Player player = plugin.getServer().getPlayer(viewer);
            if (player != null && player.isOnline()) {
                despawn(player);
            }
        }
        viewers.clear();
        plugin.getNPCManager().removeNPC(this);
    }

    @Override
    public void setPose(@NonNull Player player, @NonNull EntityPose pose) {
        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createPoseMetadataPacket(entityId, pose));
    }

    @Override
    public void teleport(@NonNull Player player, @NonNull Location newLocation) {

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createTeleportPacket(entityId, newLocation));
    }


    @Override
    public void setEquipment(@NonNull Player player, @NonNull Map<EquipmentSlot, ItemStack> equipment) {
        if (equipment.isEmpty()) return;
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

    @Override
    public @NotNull SkinDto getSkin() {
        TextureProperty textureProperty = profile.getTextureProperties().stream().findFirst().orElseThrow(()-> new IllegalStateException("Profile has no skin textures!"));
        String signature = textureProperty.getSignature();

        if (signature == null){
            signature = "";
        }
        return SkinDto.of(textureProperty.getValue(), signature);
    }


}