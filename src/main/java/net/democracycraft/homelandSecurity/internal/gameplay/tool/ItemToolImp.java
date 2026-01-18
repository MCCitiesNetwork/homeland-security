package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public abstract class ItemToolImp<ParameterType, EventType extends Event> extends ToolImp<ParameterType, EventType> implements ItemTool<ParameterType, EventType> {

    private final ItemStack itemStack;

    public ItemToolImp(KeyedDescribable describable, ItemStack itemStack) {
        super(describable);
        this.itemStack = itemStack;
    }

    @Override
    public @NotNull ItemStack getItemStack() {
        return itemStack;
    }
}
