package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Event fired when a brushable clue is fully revealed (extracted) by a player.
 */
public class BrushableClueRevealEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull PacketBrushableAdapter brushableAdapter;
    private final @NotNull Location location;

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
    public @NotNull PacketBrushableAdapter brushableAdapter() {
        return brushableAdapter;
    }

    /**
     * Gets the clue associated with this brushable, if any.
     *
     * @return an Optional containing the clue, or empty if not associated with a clue
     */
    public @NotNull Optional<Clue<?>> clue() {
        return brushableAdapter.clue();
    }

    /**
     * Gets the investigation associated with this brushable, if any.
     *
     * @return an Optional containing the investigation, or empty if not associated with an investigation
     */
    public @NotNull Optional<Investigation<?, ?>> investigation() {
        return brushableAdapter.investigation();
    }

    /**
     * Gets the location where the clue was revealed.
     *
     * @return the location
     */
    public @NotNull Location location() {
        return location;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

