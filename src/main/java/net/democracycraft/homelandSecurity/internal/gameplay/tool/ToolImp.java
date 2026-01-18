package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class ToolImp<ParameterType, EventType extends Event> implements Tool<ParameterType,EventType> {


    protected final KeyedDescribable describable;

    public ToolImp(@NotNull KeyedDescribable describable) {
        this.describable = describable;
    }


    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return describable;
    }
}
