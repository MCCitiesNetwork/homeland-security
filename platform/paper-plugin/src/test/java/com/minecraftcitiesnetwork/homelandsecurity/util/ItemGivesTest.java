package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** A give hands over a copy, and what does not fit is dropped, never lost. */
class ItemGivesTest {

    @Test
    @DisplayName("the stack kept by the registry is never the one the inventory merges into")
    void aCopyIsGiven() {
        ItemStack kept = Mockito.mock(ItemStack.class);
        ItemStack copy = Mockito.mock(ItemStack.class);
        Mockito.when(kept.clone()).thenReturn(copy);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        Mockito.when(inventory.addItem(Mockito.any(ItemStack[].class))).thenReturn(new HashMap<>());
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getInventory()).thenReturn(inventory);

        ItemGives.giveOrDrop(player, kept);

        Mockito.verify(inventory).addItem(copy);
        Mockito.verify(inventory, Mockito.never()).addItem(kept);
    }

    @Test
    @DisplayName("what a full inventory cannot hold lands at the player's feet")
    void leftoversAreDropped() {
        ItemStack kept = Mockito.mock(ItemStack.class);
        ItemStack copy = Mockito.mock(ItemStack.class);
        ItemStack leftover = Mockito.mock(ItemStack.class);
        Mockito.when(kept.clone()).thenReturn(copy);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        Mockito.when(inventory.addItem(Mockito.any(ItemStack[].class))).thenReturn(new HashMap<>(Map.of(0, leftover)));
        World world = Mockito.mock(World.class);
        Location feet = Mockito.mock(Location.class);
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getInventory()).thenReturn(inventory);
        Mockito.when(player.getWorld()).thenReturn(world);
        Mockito.when(player.getLocation()).thenReturn(feet);

        ItemGives.giveOrDrop(player, kept);

        Mockito.verify(world).dropItemNaturally(Mockito.eq(feet), Mockito.eq(leftover), Mockito.any());
        Assertions.assertThat(Mockito.mockingDetails(world).getInvocations()).hasSize(1);
    }

    @Test
    @DisplayName("what an owned give drops only the player it was given to may pick up")
    void ownedLeftoversAreLockedToThePlayer() {
        ItemStack kept = Mockito.mock(ItemStack.class);
        ItemStack copy = Mockito.mock(ItemStack.class);
        ItemStack leftover = Mockito.mock(ItemStack.class);
        Mockito.when(kept.clone()).thenReturn(copy);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        Mockito.when(inventory.addItem(Mockito.any(ItemStack[].class))).thenReturn(new HashMap<>(Map.of(0, leftover)));
        World world = Mockito.mock(World.class);
        Location feet = Mockito.mock(Location.class);
        UUID owner = UUID.fromString("5b0e7c3d-4a1f-4c2e-9d8b-7a6f5e4d3c2b");
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getInventory()).thenReturn(inventory);
        Mockito.when(player.getWorld()).thenReturn(world);
        Mockito.when(player.getLocation()).thenReturn(feet);
        Mockito.when(player.getUniqueId()).thenReturn(owner);
        Item dropped = Mockito.mock(Item.class);
        Mockito.when(world.dropItemNaturally(Mockito.eq(feet), Mockito.eq(leftover), Mockito.any()))
                .thenAnswer(invocation -> {
                    Consumer<? super Item> onDrop = invocation.getArgument(2);
                    onDrop.accept(dropped);
                    return dropped;
                });

        ItemGives.giveOrDropOwned(player, kept);

        Mockito.verify(dropped).setOwner(owner);
    }
}
