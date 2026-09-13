package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay;

import net.democracycraft.homelandSecurity.HomelandSecurity;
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
public class ReplayQuitListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public ReplayQuitListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onViewerQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();

        if (!plugin.isReplayManagerReady()) {
            return;
        }
        if (!plugin.getReplayManager().isViewing(player.getUniqueId())) {
            return;
        }

        plugin.getReplayManager().leaveOnDisconnect(player);
    }
}
