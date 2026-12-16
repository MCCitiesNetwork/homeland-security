package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerJailedEvent;

/**
 * A fugitive has been brought back into the sentence they ran from. Not a new sentence - the
 * {@link PlayerJailedEvent} for that one has already fired - which is why this is its own event
 * rather than a second jailing.
 */
public class PlayerRecapturedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull JailHistoryDto jailHistory;
    private final @NotNull Player player;
    private final boolean absent;

    /**
     * @param jailHistory the {@code RECAPTURE} row just recorded
     * @param player      the recaptured prisoner
     * @param absent      whether they were not here to be moved: their next login resumes the clock
     */
    public PlayerRecapturedEvent(@NotNull JailHistoryDto jailHistory, @NotNull Player player, boolean absent) {
        this.jailHistory = Objects.requireNonNull(jailHistory, "jailHistory");
        this.player = Objects.requireNonNull(player, "player");
        this.absent = absent;
    }

    public @NotNull JailHistoryDto jailHistory() {
        return jailHistory;
    }

    public @NotNull Player player() {
        return player;
    }

    public boolean isAbsent() {
        return absent;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
