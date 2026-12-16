package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface ItemTool<EventType extends Event> extends Tool<EventType> {

    @NotNull ItemStack itemStack();

}
