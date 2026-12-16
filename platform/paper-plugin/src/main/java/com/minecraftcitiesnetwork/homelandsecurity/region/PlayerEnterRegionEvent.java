package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class PlayerEnterRegionEvent extends RegionEvent{

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player player;

    public PlayerEnterRegionEvent(@NotNull Region region, @NotNull Player player) {
        super(region);
        this.player = player;
    }

    public @NotNull Player player() {
        return player;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
