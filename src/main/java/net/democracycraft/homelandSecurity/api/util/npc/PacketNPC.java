package net.democracycraft.homelandSecurity.api.util.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.npc.PacketNPCImp;
import net.democracycraft.homelandSecurity.internal.util.npc.PlayerSnapshot;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Contract for an in-game NPC controlled via PacketEvents.
 * Implementations should send player-specific packets to render and update the NPC.
 */
public interface PacketNPC extends NPC {

    /**
     * Updates the NPC pose for the given player.
     * @param player target player receiving the update
     * @param pose desired entity pose (e.g., STANDING, SLEEPING)
     */
    void setPose(@NotNull Player player,@NotNull  EntityPose pose);

    /**
     * Teleports the NPC to the given location for the given player.
     * @param player target player receiving the update
     * @param location destination location (world, x/y/z, yaw/pitch)
     */
    void teleport(@NotNull Player player,@NotNull Location location);

    /**
     * Sets equipment of the NPC for the given player.
     * Provide a mapping of equipment slots to item stacks (per PacketEvents protocol types).
     * @param player target player receiving the update
     * @param equipment map of slot -> item to apply
     */
    void setEquipment(@NotNull Player player,@NotNull  Map<EquipmentSlot, ItemStack> equipment);

    void setHeadRotation(@NotNull Player player,@NotNull Location location);

    /**
     * Plays the main-arm swing animation for the given player - the visible half of an attack.
     * @param player target player receiving the animation
     */
    void swingMainArm(@NotNull Player player);

    /**
     * Plays the hurt animation - the red damage flash - for the given player.
     * @param player target player receiving the animation
     */
    void playHurtAnimation(@NotNull Player player);

    /**
     * Rotates the NPC on the spot for the given player: body rotation and head look together, so
     * the head never lags the body.
     * @param player target player receiving the update
     * @param yaw body and head yaw in degrees
     * @param pitch pitch in degrees
     */
    void setRotation(@NotNull Player player, float yaw, float pitch);

    /**
     * Moves the NPC by a small delta with a rotation, for the given player - the walking update.
     * Deltas are in blocks and must stay within the roughly eight blocks the packet encoding can
     * carry; larger gaps need {@link #teleport(Player, Location)}.
     * @param player target player receiving the update
     * @param deltaX movement along X in blocks
     * @param deltaY movement along Y in blocks
     * @param deltaZ movement along Z in blocks
     * @param yaw body and head yaw in degrees
     * @param pitch pitch in degrees
     */
    void moveRelative(@NotNull Player player, double deltaX, double deltaY, double deltaZ, float yaw, float pitch);

    @NotNull
    @Contract("_,_ -> new")
    static PacketNPC fromPlayer(@NotNull Player player, @NotNull HomelandSecurity plugin){
        return new PacketNPCImp(player, plugin);
    }

    @NotNull
    @Contract("_,_ -> new")
    static PacketNPC fromSnapshot(@NotNull PlayerSnapshot snapshot, @NotNull HomelandSecurity plugin){
        return new PacketNPCImp(snapshot, plugin);
    }

    int getEntityId();

    /** The {@code textures} property the NPC wears. */
    @NotNull ProfileProperty getSkin();

}
