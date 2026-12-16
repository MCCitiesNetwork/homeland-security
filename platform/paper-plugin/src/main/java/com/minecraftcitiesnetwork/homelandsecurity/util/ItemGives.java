package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Giving a player an item without losing what does not fit. */
public final class ItemGives {

    private ItemGives() {
    }

    /**
     * Gives the player a copy of the stack. What the inventory has no room for is dropped at their
     * feet, so nothing is lost. The stack handed in is never given, so a stack kept by a registry or
     * a clue is never changed by the inventory merging into it.
     */
    public static void giveOrDrop(@NotNull Player player, @NotNull ItemStack stack) {
        give(player, stack, dropped -> { });
    }

    /**
     * As {@link #giveOrDrop}, and what is dropped only this player may pick up: a clue handed to a
     * detective is theirs, and nobody else earned it.
     */
    public static void giveOrDropOwned(@NotNull Player player, @NotNull ItemStack stack) {
        UUID owner = player.getUniqueId();
        give(player, stack, dropped -> dropped.setOwner(owner));
    }

    private static void give(@NotNull Player player, @NotNull ItemStack stack, @NotNull Consumer<Item> onDrop) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack.clone());
        if (leftovers.isEmpty()) {
            return;
        }
        Location feet = Positions.of(player);
        leftovers.values().forEach(leftover -> player.getWorld().dropItemNaturally(feet, leftover, onDrop));
    }
}
