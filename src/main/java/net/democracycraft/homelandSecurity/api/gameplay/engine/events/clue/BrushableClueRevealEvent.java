package net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Event fired when a brushable clue is fully revealed (extracted) by a player.
 */
public class BrushableClueRevealEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final PacketBrushableAdapter brushableAdapter;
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
            @NotNull PacketBrushableAdapter brushableAdapter,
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
    public @NotNull PacketBrushableAdapter getBrushableAdapter() {
        return brushableAdapter;
    }

    /**
     * Gets the clue associated with this brushable, if any.
     *
     * @return an Optional containing the clue, or empty if not associated with a clue
     */
    public @NotNull Optional<Clue<?>> getClue() {
        return brushableAdapter.getClue();
    }

    /**
     * Gets the investigation associated with this brushable, if any.
     *
     * @return an Optional containing the investigation, or empty if not associated with an investigation
     */
    public @NotNull Optional<Investigation<?, ?>> getInvestigation() {
        return brushableAdapter.getInvestigation();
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

