package net.democracycraft.homelandSecurity.internal.util.npc;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class PacketNPCImp extends NPCImp implements PacketNPC  {

    private final int entityId;
    private final UserProfile profile;

    private final Location location;

    private final PacketEventsAPI<?> packetEvents;

    private final PlayerSnapshot playerSnapshot;

    /**
     * Whether this NPC lives in the {@code NPCManager}. A registered NPC is world furniture: the
     * display listener re-spawns it to any player whose chunk loads. Replay actors pass false -
     * they are per-viewer packets and must never be shown to a player who is not watching.
     */
    private final boolean registerInManager;

    protected PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NotNull HomelandSecurity plugin, boolean registerInManager) {
        super(plugin, playerSnapshot.location());
        this.location = playerSnapshot.location();
        this.packetEvents = plugin.getPacketEventsAPI();
        this.entityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);
        this.playerSnapshot = playerSnapshot;
        this.registerInManager = registerInManager;
        this.profile = new UserProfile(UUID.randomUUID(), playerSnapshot.profile().getName());

        this.profile.setTextureProperties(playerSnapshot.profile().getTextureProperties());

        if (registerInManager) {
            plugin.getNPCManager().addNPC(this);
        }
    }

    public PacketNPCImp(@NotNull PlayerSnapshot playerSnapshot, @NotNull HomelandSecurity plugin) {
        this(playerSnapshot, plugin, true);
    }

    public PacketNPCImp(@NotNull Player player, @NotNull HomelandSecurity plugin) {
        this(PlayerSnapshot.extractFromPlayer(player, false), plugin, true);
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return profile.getUUID();
    }

    @Override
    public void spawn(@NotNull Player player) {
        // destroy() unregisters; re-register so interact lookups by entityId resolve after scene reactivation
        if (registerInManager && plugin.getNPCManager().getPacketNPCByEntityId(entityId) == null) {
            plugin.getNPCManager().addNPC(this);
        }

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

        if(isCorpseAgainstWall(location)){
            setPose(player, EntityPose.SWIMMING);
        } else {
            setPose(player, EntityPose.SLEEPING);
        }

        packetEvents.getPlayerManager().sendPacket(player,
                PacketNPCFactory.createInfoPacket(profile, false));

        viewers.add(player.getUniqueId());
    }

    /**
     * Checks if there's a solid block adjacent to the corpse location in any horizontal direction
     * (up to 1.5 blocks away). Returns true if corpse should be in crawl pose.
     */
    private boolean isCorpseAgainstWall(@NotNull Location loc) {
        Location checkLoc = loc.clone().toCenterLocation();
        double checkDistance = 2.0;

        // Check all 4 cardinal directions
        Vector[] directions = {
            new Vector(1, 0, 0),    // +X
            new Vector(-1, 0, 0),   // -X
            new Vector(0, 0, 1),    // +Z
            new Vector(0, 0, -1)    // -Z
        };

        for (Vector dir : directions) {
            Location testLoc = checkLoc.clone().add(dir.multiply(checkDistance));
            if (!testLoc.getBlock().isPassable()) {
                return true;
            }
        }

        return false;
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
        plugin.getNPCManager().removeNPC(this);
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


    public @NotNull PlayerSnapshot getPlayerSnapshot() {
        return playerSnapshot;
    }

    /** The tab-list profile this NPC renders under - its own random UUID, the portrayed player's name and skin. */
    protected @NotNull UserProfile getProfile() {
        return profile;
    }

    protected @NotNull PacketEventsAPI<?> getPacketEvents() {
        return packetEvents;
    }
}