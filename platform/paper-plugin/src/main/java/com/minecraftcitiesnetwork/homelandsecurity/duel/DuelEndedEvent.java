package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A duel is over, however it ended. From here on a killing between the two is a crime again.
 */
public class DuelEndedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    /** Why the duel ended. */
    public enum Cause {
        /** One of them called it off. */
        ENDED,
        /** One of them died, to the other or to anything else. */
        DEATH,
        /** It ran its configured length. */
        TIME,
        /** One of them left the server. */
        QUIT,
        /** Somebody outside it got involved: they hit one of the two, or one of the two hit them. */
        INTERRUPTED
    }

    private final @NotNull Duel duel;
    private final @NotNull Cause cause;
    private final @Nullable UUID endedBy;

    /**
     * @param duel    the duel that ended
     * @param cause   why
     * @param endedBy whose action ended it: a duellist, or for an interruption whoever dealt the hit
     *                that broke it up
     */
    public DuelEndedEvent(@NotNull Duel duel, @NotNull Cause cause, @NotNull UUID endedBy) {
        this.duel = Objects.requireNonNull(duel, "duel");
        this.cause = Objects.requireNonNull(cause, "cause");
        this.endedBy = Objects.requireNonNull(endedBy, "endedBy");
    }

    /**
     * A duel that nobody's action ended, as when time ran out.
     *
     * @param duel  the duel that ended
     * @param cause why
     */
    public DuelEndedEvent(@NotNull Duel duel, @NotNull Cause cause) {
        this.duel = Objects.requireNonNull(duel, "duel");
        this.cause = Objects.requireNonNull(cause, "cause");
        this.endedBy = null;
    }

    public @NotNull Duel duel() {
        return duel;
    }

    public @NotNull Cause cause() {
        return cause;
    }

    /** Whose action ended the duel, or empty when none did, as when time ran out. */
    public @NotNull Optional<UUID> endedBy() {
        return Optional.ofNullable(endedBy);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
