package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A player with a wanted level has come online. Fired once their record has been read, a moment
 * after the join itself, and only while they are still online.
 */
public class WantedPlayerJoinedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player player;
    private final int wantedLevel;

    public WantedPlayerJoinedEvent(@NotNull Player player, int wantedLevel) {
        this.player = Objects.requireNonNull(player, "player");
        this.wantedLevel = wantedLevel;
    }

    public @NotNull Player player() {
        return player;
    }

    public int wantedLevel() {
        return wantedLevel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
