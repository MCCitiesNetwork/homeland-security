package net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player starts a clue search minigame.
 * <p>
 * This event is cancellable - if cancelled, the minigame will not start.
 */
public class ClueSearchStartEvent extends HomelandSecurityPlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final MurderInvestigation investigation;
    private final Minigame minigame;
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

    public @NotNull MurderInvestigation getInvestigation() {
        return investigation;
    }

    public @NotNull Minigame getMinigame() {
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

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
