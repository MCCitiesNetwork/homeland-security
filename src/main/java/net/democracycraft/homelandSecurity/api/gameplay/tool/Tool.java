package net.democracycraft.homelandSecurity.api.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.activable.EventActivable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface Tool<ParameterType, EventType extends Event> extends EventActivable<ParameterType,EventType> {
    @NotNull KeyedDescribable getKeyedDescribable();
}
