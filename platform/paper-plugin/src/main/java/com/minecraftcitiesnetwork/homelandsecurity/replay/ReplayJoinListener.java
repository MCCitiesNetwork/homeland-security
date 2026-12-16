package com.minecraftcitiesnetwork.homelandsecurity.replay;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Finishes the restore of a player who last left the server inside a replay - a disconnection or
 * a shutdown mid-replay leaves their session row behind, and this is the join-side half that
 * reads it, puts them back and deletes it. A player with no row costs one lookup and nothing else.
 */
public final class ReplayJoinListener implements Listener {

    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public ReplayJoinListener(@NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        if (!isReplayManagerReady.getAsBoolean()) {
            return;
        }
        replayManager.get().restoreIfPending(event.getPlayer());
    }
}
