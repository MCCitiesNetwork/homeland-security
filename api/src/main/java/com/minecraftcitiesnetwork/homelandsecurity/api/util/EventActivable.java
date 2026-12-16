package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface EventActivable<ParameterType, EventType extends Event> {

    @NotNull Class<EventType> eventClass();

    void activate(@NotNull ParameterType parameter, @NotNull EventType event);

}
