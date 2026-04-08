package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public abstract class ItemToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends ToolImp<ToolConfigType, EventType> implements ItemTool<EventType> {

    protected final ItemStack itemStack;

    public ItemToolImp(
            @NotNull ToolConfigType config,
            @NotNull ItemStack itemStack,
            @NotNull Class<EventType> eventClass,
            @NotNull HomelandSecurity plugin
    ) {
        super(
                config,
                eventClass,
                plugin
        );
        this.itemStack = itemStack;
    }

    @Override
    public @NotNull ItemStack getItemStack() {
        return itemStack;
    }
}
