package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Recovers replay actors the viewer's client never received. A join teleports the viewer into the
 * scene and spawns the actors in the same instant - but a spawn packet for a chunk the client has
 * not loaded yet is silently discarded, and replay actors are deliberately outside the NPC
 * registry whose display listener recovers everything else on chunk loads. So when a chunk
 * reaches a viewer's client, their replay re-renders whatever actors stand in it.
 */
public class ReplayChunkListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public ReplayChunkListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onViewerChunkLoad(@NotNull PlayerChunkLoadEvent event) {
        // Readiness first: this listener registers before the manager is built in lateInit.
        if (!plugin.isReplayManagerReady()) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.getReplayManager().isViewing(player.getUniqueId())) {
            return;
        }
        plugin.getReplayManager().refreshChunkForViewer(
                player,
                event.getWorld().getUID(),
                event.getChunk().getX(),
                event.getChunk().getZ());
    }
}
