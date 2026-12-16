package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Container record to transport data extracted from a real Player.
 */
public record PlayerSnapshot(@NotNull UserProfile profile, @NotNull Location location, @NotNull Map<EquipmentSlot, ItemStack> equipment) {


    /**
     * Extracts all necessary information from a Bukkit Player to clone them into an NPC.
     * Converts inventory and generates the profile.
     *
     * @param player    The Bukkit player to clone.
     * @param copyItems Whether to copy the player's current equipment.
     * @return A snapshot with the profile, location, and converted equipment.
     */
    public static @NotNull PlayerSnapshot extractFromPlayer(@NotNull Player player, boolean copyItems) {
        UserProfile profile = getUserProfile(player);
        // Extract Location
        Location location = Positions.of(player);

        // Extract and convert Equipment (if requested)
        Map<EquipmentSlot, ItemStack> equipment = new HashMap<>();

        if (copyItems) {
            // We use SpigotConversionUtil to safely transition from Bukkit -> PacketEvents
            equipment.put(EquipmentSlot.MAIN_HAND, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getItemInMainHand()));
            equipment.put(EquipmentSlot.OFF_HAND, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getItemInOffHand()));
            equipment.put(EquipmentSlot.HELMET, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getHelmet()));
            equipment.put(EquipmentSlot.CHEST_PLATE, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getChestplate()));
            equipment.put(EquipmentSlot.LEGGINGS, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getLeggings()));
            equipment.put(EquipmentSlot.BOOTS, SpigotConversionUtil.fromBukkitItemStack(player.getInventory().getBoots()));
        }

        return new PlayerSnapshot(profile, location, equipment);
    }

    private static @NotNull UserProfile getUserProfile(@NotNull Player player) {
        UserProfile profile = new UserProfile(player.getUniqueId(), player.getName());

        if (player.getPlayerProfile().hasTextures()) {
            List<TextureProperty> textureProperties = new ArrayList<>();
            for (ProfileProperty prop : player.getPlayerProfile().getProperties()) {
                textureProperties.add(new TextureProperty(prop.getName(), prop.getValue(), prop.getSignature()));
            }
            profile.setTextureProperties(textureProperties);
        }
        return profile;
    }
}