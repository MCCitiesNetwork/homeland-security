package net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired before a player uses a tool.
 * This event is cancellable - cancelling it will prevent the tool from being used.
 */
public class ToolUsePreEvent extends HomelandSecurityPlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Tool<?> tool;
    private final Event originalEvent;
    private boolean cancelled = false;

    public ToolUsePreEvent(@NotNull Player player, @NotNull Tool<?> tool, @NotNull Event originalEvent) {
        super(player);
        this.tool = tool;
        this.originalEvent = originalEvent;
    }

    /**
     * Gets the tool being used.
     *
     * @return the tool
     */
    public @NotNull Tool<?> getTool() {
        return tool;
    }

    /**
     * Gets the original Bukkit event that triggered this tool use.
     *
     * @return the original event
     */
    public @NotNull Event getOriginalEvent() {
        return originalEvent;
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

