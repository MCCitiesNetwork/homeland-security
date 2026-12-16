package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Reads items that were stored as bytes. */
public final class StoredItems {

    private StoredItems() {
    }

    /**
     * The item stored in {@code itemBytes}. Empty bytes are air, and so are bytes this server cannot
     * read, such as ones written by another version.
     */
    public static @NotNull ItemStack read(byte @NotNull [] itemBytes) {
        if (itemBytes.length == 0) {
            return new ItemStack(Material.AIR);
        }
        try {
            return ItemStack.deserializeBytes(itemBytes);
        } catch (IllegalArgumentException | IllegalStateException unreadableItem) {
            return new ItemStack(Material.AIR);
        }
    }
}
