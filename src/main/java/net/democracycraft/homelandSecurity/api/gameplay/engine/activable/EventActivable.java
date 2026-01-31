package net.democracycraft.homelandSecurity.api.gameplay.engine.activable;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface EventActivable<ParameterType, EventType extends Event> {

    @NotNull Class<EventType> getEventClass();

    void activate(@NotNull ParameterType parameter, @NotNull EventType event);

}
