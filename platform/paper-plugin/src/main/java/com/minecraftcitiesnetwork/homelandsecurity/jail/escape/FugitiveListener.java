package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Persists fugitive state across sessions.
 * <p>
 * On quit the accumulated time-at-large is checkpointed and only the in-memory cache entry is
 * dropped — the persisted flag survives, so relogging cannot launder fugitive status. Restoring
 * the flag on join is owned by {@code JailSentenceListener}, which chains the restore before the
 * sentence-resume decision to avoid racing it.
 */
public final class FugitiveListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<JailingManager> jailingManager;

    public FugitiveListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<JailingManager> jailingManager) {
        this.plugin = plugin;
        this.logger = logger;
        this.jailingManager = jailingManager;
    }

    @EventHandler
    public void onPlayerLeave(@NotNull PlayerQuitEvent event){
        var player = event.getPlayer();
        var fugitiveManager = jailingManager.get().fugitiveManager();

        if (!fugitiveManager.isFugitive(player)) {
            return;
        }

        if (fugitiveManager instanceof FugitiveManagerImp fugitiveManagerImp) {
            // Checkpoint the time ledger, then drop only the cache entry: the persisted flag stays.
            // The cache mutation hops back to the main thread — the future completes on a DB thread.
            fugitiveManagerImp.updateStatus(player)
                    .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin,
                            () -> fugitiveManager.removeFugitive(player)))
                    .exceptionally(ex -> {
                        StyledLog.warn(logger, "Jail", "Failed to checkpoint fugitive status for " + player.getName(), ex);
                        plugin.getServer().getScheduler().runTask(plugin,
                                () -> fugitiveManager.removeFugitive(player));
                        return null;
                    });
        } else {
            fugitiveManager.removeFugitive(player);
        }
    }
}
