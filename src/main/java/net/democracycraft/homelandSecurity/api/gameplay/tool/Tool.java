package net.democracycraft.homelandSecurity.api.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.activable.EventActivable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface Tool<EventType extends Event> extends EventActivable<Player,EventType>, KeyedDescribable {
    @NotNull KeyedDescribable getKeyedDescribable();
}
