package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a clue is brushed all the way out of the ground at a crime scene, for the
 * detective running that case's search. Brushing part of the way finds nothing and fires nothing.
 * <p>
 * Listen to this event to award progress when clues are brushed.
 */
public class ClueBrushEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Clue<?> clue;
    private final @NotNull Investigation<?, ?> investigation;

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
