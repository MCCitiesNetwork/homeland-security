package net.democracycraft.homelandSecurity.api.util.npc;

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
    void setPose(Player player, EntityPose pose);

    /**
     * Teleports the NPC to the given location for the given player.
     * @param player target player receiving the update
     * @param location destination location (world, x/y/z, yaw/pitch)
     */
    void teleport(Player player, Location location);

    /**
     * Sets equipment of the NPC for the given player.
     * Provide a mapping of equipment slots to item stacks (per PacketEvents protocol types).
     * @param player target player receiving the update
     * @param equipment map of slot -> item to apply
     */
    void setEquipment(Player player, Map<EquipmentSlot, ItemStack> equipment);

    void setHeadRotation(@NotNull Player player,@NotNull Location location);

    @NotNull
    @Contract("_,_ -> new")
    static PacketNPC fromPlayer(Player player, HomelandSecurity plugin){
        return new PacketNPCImp(player, plugin);
    }

    @NotNull
    @Contract("_,_ -> new")
    static PacketNPC fromSnapshot(PlayerSnapshot snapshot, HomelandSecurity plugin){
        return new PacketNPCImp(snapshot, plugin);
    }

    int getEntityId();
}
