package com.minecraftcitiesnetwork.homelandsecurity.replay;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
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
public final class ReplayChunkListener implements Listener {

    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public ReplayChunkListener(@NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler
    public void onViewerChunkLoad(@NotNull PlayerChunkLoadEvent event) {
        // Readiness first: this listener registers before the manager is built in lateInit.
        if (!isReplayManagerReady.getAsBoolean()) {
            return;
        }
        Player player = event.getPlayer();
        if (!replayManager.get().isViewing(player.getUniqueId())) {
            return;
        }
        replayManager.get().refreshChunkForViewer(
                player,
                event.getWorld().getUID(),
                event.getChunk().getX(),
                event.getChunk().getZ());
    }
}
