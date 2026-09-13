package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Finishes the restore of a player who last left the server inside a replay - a disconnection or
 * a shutdown mid-replay leaves their session row behind, and this is the join-side half that
 * reads it, puts them back and deletes it. A player with no row costs one lookup and nothing else.
 */
public class ReplayJoinListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public ReplayJoinListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        if (!plugin.isReplayManagerReady()) {
            return;
        }
        plugin.getReplayManager().restoreIfPending(event.getPlayer());
    }
}
