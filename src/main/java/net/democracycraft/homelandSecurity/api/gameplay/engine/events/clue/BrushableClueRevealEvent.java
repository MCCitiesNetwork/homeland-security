package net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a brushable clue is revealed by a player.
 */
public class BrushableClueRevealEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final BrushableAdapter brushableAdapter;
    private final Location location;

    /**
     * Creates a new BrushableClueRevealEvent.
     *
     * @param player           the player who revealed the clue
     * @param brushableAdapter the brushable adapter that was revealed
     * @param location         the location where the clue was revealed
     */
    public BrushableClueRevealEvent(
            @NotNull Player player,
            @NotNull BrushableAdapter brushableAdapter,
            @NotNull Location location
    ) {
        super(player);
        this.brushableAdapter = brushableAdapter;
        this.location = location;
    }

    /**
     * Gets the brushable adapter that was revealed.
     *
     * @return the brushable adapter
     */
    public @NotNull BrushableAdapter getBrushableAdapter() {
        return brushableAdapter;
    }

    /**
     * Gets the location where the clue was revealed.
     *
     * @return the location
     */
    public @NotNull Location getLocation() {
        return location;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

