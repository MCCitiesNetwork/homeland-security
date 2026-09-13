package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Blocks the teleports of replay viewers. A viewer stands wherever the replay put them, in
 * whatever gamemode the config chose - a {@code /home} or an ender pearl from inside a replay
 * would carry that state out into the world. The manager's own moves - the join teleport, the
 * restore - carry the {@link PluginTeleport} pass and go through; everything else is refused and
 * told how to leave properly.
 */
public class ReplayEscapeListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public ReplayEscapeListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onReplayViewerTeleport(@NotNull PlayerTeleportEvent event) {
        Player player = event.getPlayer();

        // The manager only exists after lateInit; a teleport before that cannot be a viewer's.
        if (!plugin.isReplayManagerReady()) {
            return;
        }
        if (!plugin.getReplayManager().isViewing(player.getUniqueId())) {
            return;
        }
        if (PluginTeleport.isPerforming(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        Messages.send(player, MessageKeys.REPLAY_NO_TELEPORT);
    }
}
