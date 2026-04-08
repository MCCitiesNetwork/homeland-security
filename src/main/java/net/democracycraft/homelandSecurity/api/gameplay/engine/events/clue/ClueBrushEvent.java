package net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player brushes/collects a clue from a crime scene.
 * <p>
 * Listen to this event to award progress when clues are brushed.
 */
public class ClueBrushEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Clue<?> clue;
    private final Investigation<?, ?> investigation;

    /**
     * Creates a new ClueBrushEvent.
     *
     * @param player        the player who brushed the clue
     * @param clue          the clue that was brushed
     * @param investigation the investigation the clue belongs to
     */
    public ClueBrushEvent(
            @NotNull Player player,
            @NotNull Clue<?> clue,
            @NotNull Investigation<?, ?> investigation
    ) {
        super(player);
        this.clue = clue;
        this.investigation = investigation;
    }

    /**
     * Gets the clue that was brushed.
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
