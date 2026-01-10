package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface ItemTool<T, EventType extends Event> extends Tool<T, EventType> {

    @NotNull ItemStack getItemStack();

}
