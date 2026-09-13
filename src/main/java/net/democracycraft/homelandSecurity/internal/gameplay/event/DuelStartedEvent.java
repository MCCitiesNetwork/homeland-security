package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.internal.gameplay.duel.Duel;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Two players have agreed to a duel: from now until it ends, a killing between them opens no case
 * and counts toward no limit.
 */
public class DuelStartedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Duel duel;
    private final long durationMs;

    public DuelStartedEvent(@NotNull Duel duel, long durationMs) {
        this.duel = Objects.requireNonNull(duel, "duel");
        this.durationMs = durationMs;
    }

    public @NotNull Duel getDuel() {
        return duel;
    }

    public long getDurationMs() {
        return durationMs;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
