package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class PlayerEnterRegionEvent extends RegionEvent{

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player player;

    public PlayerEnterRegionEvent(@NotNull Region region, @NotNull Player player) {
        super(region);
        this.player = player;
    }

    public @NotNull Player getPlayer() {
        return player;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
