package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;

/**
 * A player's inventory, and a crafting grid, as arrays. The server declares them with their elements nullable, which a
 * null checker reads as the array itself: an empty slot is null, the array never is.
 */
public final class Contents {

    private Contents() {
    }

    /** Every slot: for a player's own, hotbar to armor to off hand. */
    @SuppressWarnings("NullAway") // The array is never null; only an empty slot is.
    public static ItemStack @NotNull [] all(@NotNull Inventory inventory) {
        return inventory.getContents();
    }

    /** The storage slots, hotbar included. */
    @SuppressWarnings("NullAway") // The array is never null; only an empty slot is.
    public static ItemStack @NotNull [] storage(@NotNull PlayerInventory inventory) {
        return inventory.getStorageContents();
    }

    /** The four armor slots. */
    @SuppressWarnings("NullAway") // The array is never null; only an empty slot is.
    public static ItemStack @NotNull [] armor(@NotNull PlayerInventory inventory) {
        return inventory.getArmorContents();
    }

    /** The slots of a crafting grid, without its result. */
    @SuppressWarnings("NullAway") // The array is never null; only an empty slot is.
    public static ItemStack @NotNull [] matrix(@NotNull CraftingInventory grid) {
        return grid.getMatrix();
    }
}
