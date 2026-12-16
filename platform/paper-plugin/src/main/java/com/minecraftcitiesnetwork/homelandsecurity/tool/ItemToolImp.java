package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.config.KeyedDescribableConfig;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public abstract class ItemToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends ToolImp<ToolConfigType, EventType>
        implements ItemTool<EventType> {

    protected final @NotNull ItemStack itemStack;

    public ItemToolImp(
            @NotNull ToolConfigType config,
            @NotNull ItemStack itemStack,
            @NotNull Class<EventType> eventClass,
            @NotNull ToolHost plugin
    ) {
        super(
                config,
                eventClass,
                plugin
        );
        this.itemStack = itemStack;
    }

    @Override
    public @NotNull ItemStack itemStack() {
        return itemStack;
    }
}
