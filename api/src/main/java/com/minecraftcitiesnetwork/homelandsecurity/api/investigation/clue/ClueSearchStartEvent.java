package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player starts a clue search minigame.
 * <p>
 * This event is cancellable - if canceled, the minigame will not start.
 */
public class ClueSearchStartEvent extends HomelandSecurityPlayerEvent implements Cancellable {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull Minigame minigame;
    private boolean cancelled = false;

    public ClueSearchStartEvent(
            @NotNull Player player,
            @NotNull MurderInvestigation investigation,
            @NotNull Minigame minigame
    ) {
        super(player);
        this.investigation = investigation;
        this.minigame = minigame;
    }

    public @NotNull MurderInvestigation investigation() {
        return investigation;
    }

    public @NotNull Minigame minigame() {
        return minigame;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
