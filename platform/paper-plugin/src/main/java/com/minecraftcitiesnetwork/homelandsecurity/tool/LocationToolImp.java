package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.LocationTool;
import com.minecraftcitiesnetwork.homelandsecurity.config.KeyedDescribableConfig;
import org.bukkit.Location;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.function.Supplier;

public abstract class LocationToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends ToolImp<ToolConfigType, EventType>
        implements LocationTool<EventType> {

    private final @NotNull Supplier<Collection<Location>> locations;

    /** @param locations asked for each time {@link #locations()} is, so a reload of the places is seen */
    public LocationToolImp(@NotNull ToolConfigType config, @NotNull Class<EventType> eventClass,
            @NotNull Supplier<Collection<Location>> locations, @NotNull ToolHost plugin) {
        super(config, eventClass, plugin);
        this.locations = locations;
    }

    @Override
    public @NotNull Collection<Location> locations() {
        return locations.get();
    }
}
