package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import org.bukkit.Chunk;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Re-masks brushable blocks for players who receive the chunk fresh.
 * <p>
 * The suspicious sand of an active search is a real block, hidden only by rewriting outgoing
 * block-change packets - and chunk data is not rewritten. Without this listener, anyone who joins,
 * relogs or walks in from outside render distance while a minigame runs receives the raw chunk and
 * sees the sand. Each chunk send is followed here by one block-change mask per registered
 * brushable in that chunk, so every viewer ends up seeing the original block.
 * <p>
 * Deliberately thread-agnostic: it only reads a concurrent registry and sends packets through
 * PacketEvents, both safe off the main thread, so it does not care which thread Paper fires the
 * event on.
 */
public final class BrushableChunkLoadListener implements Listener {

    private final @NotNull InvestigationHost plugin;

    public BrushableChunkLoadListener(@NotNull InvestigationHost plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onPlayerChunkLoad(@NotNull PlayerChunkLoadEvent event) {
        Chunk chunk = event.getChunk();

        for (PacketBrushableAdapter adapter : plugin.packetBrushableManager()
                .getAdaptersInChunk(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ())) {
            adapter.refresh(event.getPlayer());
        }
    }
}
