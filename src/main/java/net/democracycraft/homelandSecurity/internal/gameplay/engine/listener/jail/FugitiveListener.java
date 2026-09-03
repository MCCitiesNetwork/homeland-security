package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.FugitiveManagerImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
public class FugitiveListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public FugitiveListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerLeave(@NotNull PlayerQuitEvent event){
        var player = event.getPlayer();
        var fugitiveManager = plugin.getJailingManager().getFugitiveManager();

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
                        StyledLog.warn(plugin.getComponentLogger(), Component.text()
                                .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                                .append(Component.text("Failed to checkpoint fugitive status for ", NamedTextColor.GRAY))
                                .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                                .append(Component.text(": " + ex.getMessage(), NamedTextColor.RED))
                                .build());
                        plugin.getServer().getScheduler().runTask(plugin,
                                () -> fugitiveManager.removeFugitive(player));
                        return null;
                    });
        } else {
            fugitiveManager.removeFugitive(player);
        }
    }
}
