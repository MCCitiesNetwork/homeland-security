package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import org.bukkit.Location;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public interface LocationTool<EventType extends Event> extends Tool<EventType> {

    @NotNull Collection<Location> locations();

}
