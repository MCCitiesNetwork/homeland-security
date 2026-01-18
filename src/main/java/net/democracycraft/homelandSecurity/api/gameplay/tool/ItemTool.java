package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface ItemTool<ParameterType, EventType extends Event> extends Tool<ParameterType, EventType> {

    @NotNull ItemStack getItemStack();

}
