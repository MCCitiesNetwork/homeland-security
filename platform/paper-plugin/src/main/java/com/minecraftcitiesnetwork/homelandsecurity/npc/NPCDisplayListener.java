package com.minecraftcitiesnetwork.homelandsecurity.npc;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Shows the registered NPCs, such as the corpses, to the players whose client receives their chunk.
 * <p>
 * A corpse is a real entity, hidden by default. Once shown to a player the server tracks it across
 * chunk loads by itself, so nothing here hides it again; but who it is shown to lasts one session,
 * and the entity itself is unsaved and gone after its chunk unloads. A chunk reaching a client
 * covers both: it follows every join and world change, and showing the corpse builds it again.
 */
public final class NPCDisplayListener implements Listener {

    private final @NotNull Supplier<NPCManager> npcManager;
    private final @NotNull Supplier<PerformanceModeManager> performanceModeManager;
    private final @NotNull BooleanSupplier isReplayManagerReady;
    private final @NotNull Supplier<ReplayManager> replayManager;

    public NPCDisplayListener(@NotNull Supplier<NPCManager> npcManager, @NotNull Supplier<PerformanceModeManager> performanceModeManager,
            @NotNull BooleanSupplier isReplayManagerReady, @NotNull Supplier<ReplayManager> replayManager) {
        this.npcManager = npcManager;
        this.performanceModeManager = performanceModeManager;
        this.isReplayManagerReady = isReplayManagerReady;
        this.replayManager = replayManager;
    }

    @EventHandler
    public void onChunkLoad(@NotNull PlayerChunkLoadEvent event) {
        Player player = event.getPlayer();
        Chunk chunk = event.getChunk();

        // Copied: showing a corpse can build its entity again, which re-registers it.
        for (NPC npc : List.copyOf(npcManager.get().getNPCsByType(NPC.class))) {
            if (isIn(npc, chunk) && mayShow(player, npc)) {
                npc.spawn(player);
            }
        }
    }

    private static boolean isIn(@NotNull NPC npc, @NotNull Chunk chunk) {
        return npc.world().equals(chunk.getWorld())
                && Chunk.getChunkKey(npc.location()) == chunk.getChunkKey();
    }

    /**
     * Whether the visibility rules let this player see the NPC: performance mode shows scene
     * corpses only from inside the scene, and a replay that has not reached the death keeps the
     * body hidden from its viewer.
     */
    private boolean mayShow(@NotNull Player player, @NotNull NPC npc) {
        if (performanceModeManager.get().shouldHideCorpseFrom(player, npc)) {
            return false;
        }
        return !(isReplayManagerReady.getAsBoolean() && replayManager.get().shouldHideCorpseFromReplayViewer(player, npc));
    }
}
