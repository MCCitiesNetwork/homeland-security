package net.democracycraft.homelandSecurity.api.gameplay.roles;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.CompletableFuture;

public interface PlayerRole extends Role{

    CompletableFuture<Component> getName();

    Iterable<ItemStack> getInventoryAtScene();
}
