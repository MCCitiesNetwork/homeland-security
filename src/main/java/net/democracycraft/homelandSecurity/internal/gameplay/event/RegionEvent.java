package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class RegionEvent extends Event {

    protected final @NotNull Region region;

    protected RegionEvent(@NotNull Region region) {
        this.region = region;
    }

    public @NotNull Region getRegion() {
        return region;
    }
}
