package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a clue is extracted/discovered by a player.
 */
public class ClueExtractEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Clue<?> clue;
    private final @NotNull Investigation<?, ?> investigation;

    /**
     * Creates a new ClueExtractEvent.
     *
     * @param player        the player who extracted the clue
     * @param clue          the clue that was extracted
     * @param investigation the investigation the clue belongs to
     */
    public ClueExtractEvent(
            @NotNull Player player,
            @NotNull Clue<?> clue,
            @NotNull Investigation<?, ?> investigation
    ) {
        super(player);
        this.clue = clue;
        this.investigation = investigation;
    }

    /**
     * Gets the clue that was extracted.
     *
     * @return the clue
     */
    public @NotNull Clue<?> clue() {
        return clue;
    }

    /**
     * Gets the investigation the clue belongs to.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> investigation() {
        return investigation;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

