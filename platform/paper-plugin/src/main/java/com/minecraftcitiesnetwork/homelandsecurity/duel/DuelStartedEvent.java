package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Two players have agreed to a duel: from now until it ends, a killing between them opens no case
 * and counts toward no limit.
 */
public class DuelStartedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Duel duel;
    private final long durationMs;

    public DuelStartedEvent(@NotNull Duel duel, long durationMs) {
        this.duel = Objects.requireNonNull(duel, "duel");
        this.durationMs = durationMs;
    }

    public @NotNull Duel duel() {
        return duel;
    }

    public long durationMs() {
        return durationMs;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
