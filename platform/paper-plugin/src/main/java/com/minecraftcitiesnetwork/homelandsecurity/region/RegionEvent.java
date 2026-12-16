package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class RegionEvent extends Event {

    protected final @NotNull Region region;

    protected RegionEvent(@NotNull Region region) {
        this.region = region;
    }

    public @NotNull Region region() {
        return region;
    }
}
