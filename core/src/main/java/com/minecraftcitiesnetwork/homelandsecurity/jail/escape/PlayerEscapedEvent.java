package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A prisoner has become a fugitive: the flag has landed, the escape has been charged, and the
 * sentence clock has stopped. Fired once per escape, at the moment the flag lands - not when they
 * first step outside, which only starts the grace countdown.
 */
public class PlayerEscapedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player player;
    private final long remainingSentenceMs;

    /**
     * @param player              the escapee
     * @param remainingSentenceMs what they still had to serve when they ran, escape penalty included
     */
    public PlayerEscapedEvent(@NotNull Player player, long remainingSentenceMs) {
        this.player = Objects.requireNonNull(player, "player");
        this.remainingSentenceMs = remainingSentenceMs;
    }

    public @NotNull Player player() {
        return player;
    }

    public long remainingSentenceMs() {
        return remainingSentenceMs;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
