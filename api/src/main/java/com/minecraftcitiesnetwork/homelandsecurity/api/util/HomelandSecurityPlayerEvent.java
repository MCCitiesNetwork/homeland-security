package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public abstract class HomelandSecurityPlayerEvent extends HomelandSecurityEvent{
    protected final @NotNull Player player;

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    public HomelandSecurityPlayerEvent(@NotNull Player player) {
        this.player = player;
    }

    public @NotNull Player player() {
        return player;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
