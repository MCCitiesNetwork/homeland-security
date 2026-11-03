package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Shows the registered NPCs - the corpses - to the players whose client receives their chunk.
 * <p>
 * A corpse is a real entity, hidden by default. Once shown to a player the server tracks it across
 * chunk loads by itself, so nothing here hides it again; but who it is shown to lasts one session,
 * and the entity itself is unsaved and gone after its chunk unloads. A chunk reaching a client
 * covers both: it follows every join and world change, and showing the corpse builds it again.
 */
public class NPCDisplayListener implements Listener {

    private final HomelandSecurity api;

    public NPCDisplayListener(HomelandSecurity api) {
        this.api = api;
    }

    @EventHandler
    public void onChunkLoad(@NotNull PlayerChunkLoadEvent event) {
        Player player = event.getPlayer();
        Chunk chunk = event.getChunk();

        // Copied: showing a corpse can build its entity again, which re-registers it.
        for (NPC npc : List.copyOf(api.getNPCManager().getNPCsByType(NPC.class))) {
            if (isIn(npc, chunk) && mayShow(player, npc)) {
                npc.spawn(player);
            }
        }
    }

    private static boolean isIn(@NotNull NPC npc, @NotNull Chunk chunk) {
        return npc.getWorld().equals(chunk.getWorld())
                && Chunk.getChunkKey(npc.getLocation()) == chunk.getChunkKey();
    }

    /**
     * Whether the visibility rules let this player see the NPC: performance mode shows scene
     * corpses only from inside the scene, and a replay that has not reached the death keeps the
     * body hidden from its viewer.
     */
    private boolean mayShow(@NotNull Player player, @NotNull NPC npc) {
        if (api.getPerformanceModeManager().shouldHideCorpseFrom(player, npc)) {
            return false;
        }
        return !(api.isReplayManagerReady() && api.getReplayManager().shouldHideCorpseFromReplayViewer(player, npc));
    }
}
