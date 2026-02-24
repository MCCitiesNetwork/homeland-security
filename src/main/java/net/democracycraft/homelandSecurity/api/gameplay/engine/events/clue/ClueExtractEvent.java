package net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a clue is extracted/discovered by a player.
 */
public class ClueExtractEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clue<?> clue;
    private final Investigation<?, ?> investigation;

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
    public @NotNull Clue<?> getClue() {
        return clue;
    }

    /**
     * Gets the investigation the clue belongs to.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

