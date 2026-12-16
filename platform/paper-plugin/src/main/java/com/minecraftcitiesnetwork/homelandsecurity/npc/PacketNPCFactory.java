package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.particle.Particle;
import com.github.retrooper.packetevents.protocol.particle.data.ParticleData;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.world.damagetype.DamageTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDamageEvent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMoveAndRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerParticle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Factory class responsible for constructing raw NMS packets via PacketEvents.
 * * PROTOCOL NOTE:
 * Metadata indices are strictly tied to the Entity inheritance tree in NMS.
 * As of Minecraft 1.20.4+, the mapping for the 'Entity' base class is:
 * [0]=Flags, [1]=Air, [2]=Name, [3]=NameVisible, [4]=Silent, [5]=NoGravity, [6]=POSE.
 */
public final class PacketNPCFactory {

    private PacketNPCFactory() {
    }

    private static final int INDEX_ENTITY_POSE = 6;

    // LivingEntity hand states: bit 0x01 is 'hand active' (using the held item), bit 0x02 picks
    // the off hand. Active main hand is what renders a bow draw, a crossbow charge, a raised
    // trident.
    private static final int INDEX_LIVING_HAND_STATES = 8;

    private static final byte HAND_STATE_IDLE = 0;

    private static final byte HAND_STATE_ACTIVE_MAIN_HAND = 0x01;

    // This controls the visibility of the Cape, Jacket, Sleeves, Pants, and Hat. It sits on the
    // Avatar class mannequins share, at 16. It was 17 before 1.21.9, and 17 is now the player's
    // absorption hearts, a float: a byte written there disconnects every client that sees the NPC.
    private static final int INDEX_SKIN_PARTS = 16;

    public static @NotNull WrapperPlayServerPlayerInfoUpdate createInfoPacket(@NotNull UserProfile profile, boolean add) {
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

    public static @NotNull WrapperPlayServerPlayerInfoUpdate createInfoPacket(@NotNull UserProfile profile, boolean add, @NotNull Component customName) {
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
    public static @NotNull WrapperPlayServerSpawnEntity createSpawnPacket(int entityId, @NotNull UserProfile profile, @NotNull Location loc) {

        var packetLocation = SpigotConversionUtil.fromBukkitLocation(loc);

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
    public static @NotNull WrapperPlayServerEntityMetadata createInitialMetadataPacket(int entityId) {
        List<EntityData<?>> meta = new ArrayList<>();

        meta.add(new EntityData<>(INDEX_SKIN_PARTS, EntityDataTypes.BYTE, (byte) 127));

        meta.add(new EntityData<>(INDEX_ENTITY_POSE, EntityDataTypes.ENTITY_POSE, EntityPose.STANDING));

        meta.add(new EntityData<>(9, EntityDataTypes.FLOAT, 20.0f));

        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    @Contract("_ -> new")
    public static @NotNull WrapperPlayServerPlayerInfoRemove createRemoveInfoPacket(@NotNull UUID uuid) {
        return new WrapperPlayServerPlayerInfoRemove(Collections.singletonList(uuid));
    }

    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityMetadata createPoseMetadataPacket(int entityId, @NotNull EntityPose pose) {
        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(INDEX_ENTITY_POSE, EntityDataTypes.ENTITY_POSE, pose));
        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    /**
     * Sets or clears the living-entity active-hand state - index 8 beside the health this class
     * already writes at 9. With a bow, crossbow or trident in the main hand, an active hand is
     * what makes the client render the draw: an arm swing on a shot reads as a punch, this reads
     * as taking aim.
     *
     * @param drawing true to raise the item in use, false to lower it again
     */
    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityMetadata createHandStateMetadataPacket(int entityId, boolean drawing) {
        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(INDEX_LIVING_HAND_STATES, EntityDataTypes.BYTE,
                drawing ? HAND_STATE_ACTIVE_MAIN_HAND : HAND_STATE_IDLE));
        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityTeleport createTeleportPacket(int entityId, @NotNull Location loc) {
        return new WrapperPlayServerEntityTeleport(
                entityId,
                new Vector3d(loc.getX(), loc.getY(), loc.getZ()),
                loc.getYaw(),
                loc.getPitch(),
                false // onGround
        );
    }

    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityEquipment createEquipmentPacket(int entityId, @NotNull Map<EquipmentSlot, ItemStack> equipment) {
        List<Equipment> list = new ArrayList<>();
        for (Map.Entry<EquipmentSlot, ItemStack> stackEntry : equipment.entrySet()) {
            list.add(new Equipment(stackEntry.getKey(), stackEntry.getValue()));
        }
        return new WrapperPlayServerEntityEquipment(entityId, list);
    }

    @Contract("_ -> new")
    public static @NotNull WrapperPlayServerDestroyEntities createDestroyPacket(int @NotNull ... entityIds) {
        return new WrapperPlayServerDestroyEntities(entityIds);
    }

    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityHeadLook createHeadLookPacket(int entityId, @NotNull Location loc) {

        return new WrapperPlayServerEntityHeadLook(entityId, loc.getYaw());
    }

    /**
     * Relative movement without rotation. Deltas are in blocks and must stay within the roughly
     * eight blocks the fixed-point encoding can carry; anything larger needs a teleport instead.
     */
    @Contract("_, _, _, _, _ -> new")
    public static @NotNull WrapperPlayServerEntityRelativeMove createRelativeMovePacket(
            int entityId, double deltaX, double deltaY, double deltaZ, boolean onGround) {
        return new WrapperPlayServerEntityRelativeMove(entityId, deltaX, deltaY, deltaZ, onGround);
    }

    /**
     * Relative movement plus body rotation in one packet - the per-tick walk of a replay actor.
     * Yaw and pitch are in degrees; the wrapper handles the byte encoding.
     */
    @Contract("_, _, _, _, _, _, _ -> new")
    public static @NotNull WrapperPlayServerEntityRelativeMoveAndRotation createRelativeMoveAndRotationPacket(
            int entityId, double deltaX, double deltaY, double deltaZ, float yaw, float pitch, boolean onGround) {
        return new WrapperPlayServerEntityRelativeMoveAndRotation(entityId, deltaX, deltaY, deltaZ, yaw, pitch, onGround);
    }

    /** Body rotation on the spot, in degrees. Send a head-yaw packet alongside or the head lags the body. */
    @Contract("_, _, _, _ -> new")
    public static @NotNull WrapperPlayServerEntityRotation createRotationPacket(
            int entityId, float yaw, float pitch, boolean onGround) {
        return new WrapperPlayServerEntityRotation(entityId, yaw, pitch, onGround);
    }

    /** Head yaw from a plain angle in degrees - the overload for callers that carry no {@link Location}. */
    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityHeadLook createHeadYawPacket(int entityId, float yaw) {
        return new WrapperPlayServerEntityHeadLook(entityId, yaw);
    }

    /**
     * One-shot entity animation - {@code SWING_MAIN_ARM} for an attack. Not {@code HURT}: that id
     * left the protocol in 1.19.4, and the wrapper writes the raw ordinal byte, so modern clients
     * ignore it - use {@link #createDamageEventPacket(int)} for the red damage flash instead.
     */
    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityAnimation createAnimationPacket(
            int entityId, WrapperPlayServerEntityAnimation.@NotNull EntityAnimationType animationType) {
        return new WrapperPlayServerEntityAnimation(entityId, animationType);
    }

    /**
     * The red damage flash for one hit, as modern clients actually render it.
     * <p>
     * The legacy route - entity-animation id 1 ("take damage") - was removed from the protocol in
     * 1.19.4; {@link WrapperPlayServerEntityAnimation} writes the raw ordinal byte with no
     * version transform, so sending it reaches a 1.21 client and does nothing. The DAMAGE_EVENT
     * packet is what triggers the flash, hurt tilt and client-side hurt sound.
     * <p>
     * {@code PLAYER_ATTACK} because every replayed hit is one player striking another. The two
     * zero ids are the raw wire values for "no source entity" (the field encodes entity id plus
     * one, zero when absent) - the attacker's real entity does not exist in the viewer's world,
     * so the flash is deliberately directionless.
     */
    @Contract("_ -> new")
    public static @NotNull WrapperPlayServerDamageEvent createDamageEventPacket(int entityId) {
        return new WrapperPlayServerDamageEvent(entityId, DamageTypes.PLAYER_ATTACK, 0, 0, null);
    }

    /**
     * Spawns a non-player packet entity - a replayed projectile. The velocity rides the spawn
     * packet itself (blocks per tick, capped by the protocol at about 3.9); yaw and pitch orient
     * the projectile along its flight.
     */
    @Contract("_, _, _, _, _, _, _ -> new")
    public static @NotNull WrapperPlayServerSpawnEntity createProjectileSpawnPacket(
            int entityId,
            @NotNull UUID uuid,
            @NotNull EntityType entityType,
            @NotNull Location location,
            float yaw,
            float pitch,
            @NotNull Vector3d velocity
    ) {
        var packetLocation = SpigotConversionUtil.fromBukkitLocation(location);
        packetLocation.setYaw(yaw);
        packetLocation.setPitch(pitch);

        return new WrapperPlayServerSpawnEntity(
                entityId,
                uuid,
                entityType,
                packetLocation,
                yaw,
                0,
                velocity
        );
    }

    /**
     * One particle at a point, visible from far away: a replayed tracer is watched from wherever
     * the viewer stands, which is often further than the client's default particle range.
     */
    @Contract("_, _, _, _ -> new")
    public static @NotNull WrapperPlayServerParticle createParticlePacket(
            @NotNull ParticleType<?> type, double x, double y, double z) {
        return new WrapperPlayServerParticle(particleOf(type), true, new Vector3d(x, y, z), new Vector3f(0.0F, 0.0F, 0.0F), 0.0F, 1);
    }

    private static <T extends ParticleData> @NotNull Particle<T> particleOf(@NotNull ParticleType<T> type) {
        return new Particle<>(type);
    }

    /** Velocity in blocks per tick, for entities already spawned. */
    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerEntityVelocity createVelocityPacket(int entityId, @NotNull Vector3d velocity) {
        return new WrapperPlayServerEntityVelocity(entityId, velocity);
    }

    /*
     * Text-display markers.
     *
     * PROTOCOL NOTE - Display / TextDisplay metadata, verified against the 26.3 server's
     * defineId order (Display and Display$TextDisplay static initializers): the Entity base
     * occupies [0..7], Display continues with [8]=interpolation start delta, [9]=transformation
     * interpolation duration, [10]=pos/rot interpolation duration, [11]=TRANSLATION (Vector3f),
     * [12]=SCALE (Vector3f), [13]/[14]=left/right rotation (Quaternion), [15]=BILLBOARD (byte:
     * 0=FIXED, 1=VERTICAL, 2=HORIZONTAL, 3=CENTER), [16]=brightness, [17]=view range,
     * [18]/[19]=shadow, [20]/[21]=width/height, [22]=glow color; TextDisplay adds [23]=TEXT
     * (component), [24]=line width, [25]=BACKGROUND COLOR (int ARGB), [26]=text opacity,
     * [27]=style flags.
     * A field written at the wrong index or type disconnects every client that sees the marker, so
     * check these again on every Minecraft version change.
     */

    private static final int INDEX_DISPLAY_TRANSLATION = 11;
    private static final int INDEX_DISPLAY_SCALE = 12;
    private static final int INDEX_DISPLAY_BILLBOARD = 15;
    private static final int INDEX_TEXT_DISPLAY_TEXT = 23;
    private static final int INDEX_TEXT_DISPLAY_BACKGROUND_COLOR = 25;

    /** Billboard CENTER: the text turns to face the viewer on both axes, like a name tag. */
    private static final byte BILLBOARD_CENTER = 3;

    /** Vanilla's own text-display background: 25% opaque black (ARGB), the name-tag look. */
    private static final int TEXT_DISPLAY_BACKGROUND_ARGB = 0x40000000;

    /**
     * Spawns a text-display packet entity - a floating marker. It carries no text yet; the
     * metadata packet does, and until it arrives the display renders nothing, so the pair can be
     * sent in either order within one flush.
     */
    @Contract("_, _, _ -> new")
    public static @NotNull WrapperPlayServerSpawnEntity createTextDisplaySpawnPacket(
            int entityId, @NotNull UUID uuid, @NotNull Location location) {
        var packetLocation = SpigotConversionUtil.fromBukkitLocation(location);

        return new WrapperPlayServerSpawnEntity(
                entityId,
                uuid,
                EntityTypes.TEXT_DISPLAY,
                packetLocation,
                packetLocation.getYaw(),
                0,
                null
        );
    }

    /**
     * The full styling of a marker text display in one metadata packet: the text, billboard
     * CENTER so it faces every viewer like a name tag, the translation lifted by
     * {@code verticalOffset} blocks (applied client-side on top of wherever the display is -
     * including a ride position, which is why a passenger marker needs no server-side lift), a
     * uniform scale, and vanilla's default translucent background.
     * <p>
     * Also the re-render packet for a text change: display transform state is plain
     * last-write-wins metadata, so resending the unchanged transform entries alongside the new
     * text is harmless.
     */
    @Contract("_, _, _, _ -> new")
    public static @NotNull WrapperPlayServerEntityMetadata createTextDisplayMetadataPacket(
            int entityId, @NotNull Component text, float scale, float verticalOffset) {
        List<EntityData<?>> meta = new ArrayList<>();

        meta.add(new EntityData<>(INDEX_DISPLAY_TRANSLATION, EntityDataTypes.VECTOR3F,
                new Vector3f(0.0f, verticalOffset, 0.0f)));
        meta.add(new EntityData<>(INDEX_DISPLAY_SCALE, EntityDataTypes.VECTOR3F,
                new Vector3f(scale, scale, scale)));
        meta.add(new EntityData<>(INDEX_DISPLAY_BILLBOARD, EntityDataTypes.BYTE, BILLBOARD_CENTER));
        meta.add(new EntityData<>(INDEX_TEXT_DISPLAY_TEXT, EntityDataTypes.ADV_COMPONENT, text));
        meta.add(new EntityData<>(INDEX_TEXT_DISPLAY_BACKGROUND_COLOR, EntityDataTypes.INT,
                TEXT_DISPLAY_BACKGROUND_ARGB));

        return new WrapperPlayServerEntityMetadata(entityId, meta);
    }

    /**
     * Mounts passengers on a vehicle, client-side only. This is what keeps an entity-anchored
     * marker glued to its entity: the client moves passengers with their vehicle itself, so the
     * marker follows every movement packet with no per-tick traffic - moving it manually
     * alongside desyncs visibly.
     * <p>
     * <b>The packet REPLACES the vehicle's whole passenger list on that client.</b> Whoever sends
     * it owns the union: two independent senders mounting one vehicle will silently knock each
     * other's passengers off. The marker layer therefore keeps at most one display per vehicle
     * and stacks lines inside its text instead of stacking displays.
     */
    @Contract("_, _ -> new")
    public static @NotNull WrapperPlayServerSetPassengers createSetPassengersPacket(
            int vehicleEntityId, int @NotNull [] passengerEntityIds) {
        return new WrapperPlayServerSetPassengers(vehicleEntityId, passengerEntityIds);
    }
}
