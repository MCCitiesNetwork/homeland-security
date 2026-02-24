package net.democracycraft.homelandSecurity.api.gameplay.engine.events;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public abstract class HomelandSecurityPlayerEvent extends HomelandSecurityEvent{
    protected final Player player;

    private static final HandlerList HANDLERS = new HandlerList();

    public HomelandSecurityPlayerEvent(@NotNull Player player) {
        this.player = player;
    }

    public @NotNull Player getPlayer() {
        return player;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
