package net.democracycraft.homelandSecurity.internal.util.npc;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NonNull;

import java.util.*;

/**
 * Factory class responsible for constructing raw NMS packets via PacketEvents.
 * * PROTOCOL NOTE:
 * Metadata indices are strictly tied to the Entity inheritance tree in NMS.
 * As of Minecraft 1.20.4+, the mapping for the 'Entity' base class is:
 * [0]=Flags, [1]=Air, [2]=Name, [3]=NameVisible, [4]=Silent, [5]=NoGravity, [6]=POSE.
 */
public class PacketNPCFactory {

    private static final int INDEX_ENTITY_POSE = 6;

    // This controls the visibility of the Cape, Jacket, Sleeves, Pants, and Hat.
    private static final int INDEX_SKIN_PARTS = 17;

    public static @NonNull WrapperPlayServerPlayerInfoUpdate createInfoPacket(UserProfile profile, boolean add) {
        EnumSet<WrapperPlayServerPlayerInfoUpdate.Action> actions = add ?
                EnumSet.of(
                        WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME
                ) :
                EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED);

        WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                profile,
                false, // Listed
                0,    // Ping
                GameMode.SURVIVAL,
                Component.text(profile.getName()), // Display Name
                null  // Chat Session
        );

        return new WrapperPlayServerPlayerInfoUpdate(actions, Collections.singletonList(info));
    }

    public static @NonNull WrapperPlayServerPlayerInfoUpdate createInfoPacket(UserProfile profile, boolean add, Component customName) {
        EnumSet<WrapperPlayServerPlayerInfoUpdate.Action> actions = add ?
                EnumSet.of(
                        WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY,
                        WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME
                ) :
                EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED);

        WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                profile,
                true, // Listed
                0,    // Ping
                GameMode.SURVIVAL,
                customName, // Display Name
                null  // Chat Session
        );

        return new WrapperPlayServerPlayerInfoUpdate(actions, Collections.singletonList(info));
    }

    @Contract("_, _, _ -> new")
    public static @NonNull WrapperPlayServerSpawnEntity createSpawnPacket(int entityId, @NonNull UserProfile profile, @NonNull Location loc) {

        com.github.retrooper.packetevents.protocol.world.Location packetLocation = new com.github.retrooper.packetevents.protocol.world.Location(loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());

        return new WrapperPlayServerSpawnEntity(
                entityId,
                profile.getUUID(),
                EntityTypes.PLAYER,
                packetLocation,
                packetLocation.getYaw(),
                0,
                null
        );
    }

    /**
     * Constructs the metadata packet to initialize the NPC state.
     *
     */
    @Contract("_ -> new")
    public static @NonNull WrapperPlayServerEntityMetadata createInitialMetadataPacket(int entityId) {
        List<EntityData<?>> meta = new ArrayList<>();

        meta.add(new EntityData<>(INDEX_SKIN_PARTS, EntityDataTypes.BYTE, (byte) 127));

        meta.add(new EntityData<>(INDEX_ENTITY_POSE, EntityDataTypes.ENTITY_POSE, EntityPose.STANDING));

        meta.add(new EntityData<>(9, EntityDataTypes.FLOAT, 20.0f));

        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    @Contract("_ -> new")
    public static @NonNull WrapperPlayServerPlayerInfoRemove createRemoveInfoPacket(UUID uuid) {
        return new WrapperPlayServerPlayerInfoRemove(Collections.singletonList(uuid));
    }

    @Contract("_, _ -> new")
    public static @NonNull WrapperPlayServerEntityMetadata createPoseMetadataPacket(int entityId, EntityPose pose) {
        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(INDEX_ENTITY_POSE, EntityDataTypes.ENTITY_POSE, pose));
        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    @Contract("_, _ -> new")
    public static @NonNull WrapperPlayServerEntityTeleport createTeleportPacket(int entityId, @NonNull Location loc) {
        return new WrapperPlayServerEntityTeleport(
                entityId,
                new Vector3d(loc.getX(), loc.getY(), loc.getZ()),
                loc.getYaw(),
                loc.getPitch(),
                false // onGround
        );
    }

    @Contract("_, _ -> new")
    public static @NonNull WrapperPlayServerEntityEquipment createEquipmentPacket(int entityId, @NonNull Map<EquipmentSlot, ItemStack> equipment) {
        List<Equipment> list = new ArrayList<>();
        for (Map.Entry<EquipmentSlot, ItemStack> stackEntry : equipment.entrySet()) {
            list.add(new Equipment(stackEntry.getKey(), stackEntry.getValue()));
        }
        return new WrapperPlayServerEntityEquipment(entityId, list);
    }

    @Contract("_ -> new")
    public static @NonNull WrapperPlayServerDestroyEntities createDestroyPacket(int... entityIds) {
        return new WrapperPlayServerDestroyEntities(entityIds);
    }

    @Contract("_, _ -> new")
    public static @NonNull WrapperPlayServerEntityHeadLook createHeadLookPacket(int entityId, @NonNull Location loc) {

        return new WrapperPlayServerEntityHeadLook(entityId, loc.getYaw());
    }
}