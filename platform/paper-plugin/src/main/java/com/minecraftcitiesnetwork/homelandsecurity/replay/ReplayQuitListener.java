package com.minecraftcitiesnetwork.homelandsecurity.replay;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Drops a disconnecting viewer out of their replay. Their session row deliberately survives -
 * the player left mid-replay standing somewhere inside a crime scene, and only the row knows
 * where they actually belong. {@link ReplayJoinListener} finishes the restore when they return.
 */
public final class ReplayQuitListener implements Listener {

    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public ReplayQuitListener(@NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler
    public void onViewerQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();

        if (!isReplayManagerReady.getAsBoolean()) {
            return;
        }
        if (!replayManager.get().isViewing(player.getUniqueId())) {
            return;
        }

        replayManager.get().leaveOnDisconnect(player);
    }
}
