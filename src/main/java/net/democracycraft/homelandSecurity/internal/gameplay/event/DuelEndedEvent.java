package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.internal.gameplay.duel.Duel;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * A duel is over, however it ended. From here on a killing between the two is a crime again.
 */
public class DuelEndedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    /** Why the duel ended. */
    public enum Cause {
        /** One of them called it off. */
        ENDED,
        /** One of them died to the other. */
        DEATH,
        /** It ran its configured length. */
        TIME,
        /** One of them left the server. */
        QUIT
    }

    private final @NotNull Duel duel;
    private final @NotNull Cause cause;
    private final @Nullable UUID endedBy;

    /**
     * @param duel    the duel that ended
     * @param cause   why
     * @param endedBy the duellist whose action ended it, or null when time did
     */
    public DuelEndedEvent(@NotNull Duel duel, @NotNull Cause cause, @Nullable UUID endedBy) {
        this.duel = Objects.requireNonNull(duel, "duel");
        this.cause = Objects.requireNonNull(cause, "cause");
        this.endedBy = endedBy;
    }

    public @NotNull Duel getDuel() {
        return duel;
    }

    public @NotNull Cause getCause() {
        return cause;
    }

    public @Nullable UUID getEndedBy() {
        return endedBy;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
