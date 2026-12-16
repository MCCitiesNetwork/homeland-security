package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerJailedEvent;

/**
 * A wanted player has turned themselves in and been booked. Fired after the jailing succeeded, so
 * the {@link PlayerJailedEvent} for the sentence has already gone out; this one says it was a
 * surrender, which the jailing alone cannot.
 */
public class PlayerSurrenderedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player player;
    private final @NotNull Region jail;
    private final int wantedLevel;

    /**
     * @param player      who walked in
     * @param jail        where they were booked
     * @param wantedLevel how wanted they were, read before the booking cleared it
     */
    public PlayerSurrenderedEvent(@NotNull Player player, @NotNull Region jail, int wantedLevel) {
        this.player = Objects.requireNonNull(player, "player");
        this.jail = Objects.requireNonNull(jail, "jail");
        this.wantedLevel = wantedLevel;
    }

    public @NotNull Player player() {
        return player;
    }

    public @NotNull Region jail() {
        return jail;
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
