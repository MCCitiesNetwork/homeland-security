package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired after a player successfully uses a tool.
 * This event is not cancellable as the action has already occurred.
 */
public class ToolUseEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Tool<?> tool;
    private final @NotNull Event originalEvent;

    public ToolUseEvent(@NotNull Player player, @NotNull Tool<?> tool, @NotNull Event originalEvent) {
        super(player);
        this.tool = tool;
        this.originalEvent = originalEvent;
    }

    /**
     * Gets the tool that was used.
     *
     * @return the tool
     */
    public @NotNull Tool<?> tool() {
        return tool;
    }

    /**
     * Gets the original Bukkit event that triggered this tool use.
     *
     * @return the original event
     */
    public @NotNull Event originalEvent() {
        return originalEvent;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

