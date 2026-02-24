package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public interface LocationTool<EventType extends Event> extends Tool<EventType> {

    @NotNull Collection<Location> getLocations();

}
