package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.LocationTool;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public abstract class LocationToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends ToolImp<ToolConfigType, EventType> implements LocationTool<EventType> {

    private final Collection<Location> locations;

    public LocationToolImp(@NotNull ToolConfigType config, Class<EventType> eventClass, @NotNull Collection<Location> locations, @NotNull HomelandSecurity plugin) {
        super(config, eventClass, plugin);
        this.locations = locations;
    }

    @Override
    public @NotNull Collection<Location> getLocations() {
        return locations;
    }
}
