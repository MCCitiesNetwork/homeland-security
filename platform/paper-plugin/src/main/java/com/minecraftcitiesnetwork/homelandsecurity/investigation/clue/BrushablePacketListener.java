package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.BlockPositionDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.BrushableMask;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.OptionalInt;

public final class BrushablePacketListener extends PacketListenerAbstract {

    private final @NotNull Plugin plugin;
    private final @NotNull PacketBrushableManager packetBrushableManagerImp;
    private final @NotNull BrushableSearches searches;

    /** Vanilla's level event for a brushed block giving up its item: dust particles and a sound. */
    private static final int BRUSH_COMPLETE_EVENT = 3008;

    /** Clue blocks already queued for a read on the next tick. */
    private final @NotNull Set<BlockPositionDto> pendingChecks = ConcurrentHashMap.newKeySet();

    public BrushablePacketListener(@NotNull Plugin plugin, @NotNull Supplier<MinigameManager> minigameManager,
            @NotNull PacketBrushableManager brushableManager) {
        super(PacketListenerPriority.HIGH);
        this.plugin = plugin;
        this.packetBrushableManagerImp = brushableManager;
        this.searches = new BrushableSearches(minigameManager);
    }

    @Override
    public void onPacketSend(@NotNull PacketSendEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;

        if (event.getPacketType() == PacketType.Play.Server.BLOCK_CHANGE) {
            maskBlockChange(event, player.getWorld());
        } else if (event.getPacketType() == PacketType.Play.Server.MULTI_BLOCK_CHANGE) {
            maskMultiBlockChange(event, player.getWorld());
        } else if (event.getPacketType() == PacketType.Play.Server.EFFECT) {
            maskCompletionEffect(event, player.getWorld());
        }
    }

    /**
     * The dust a clue gives off when brushed out names the suspicious sand, so players saw sand
     * burst out of a grass block. It is sent as the disguise block instead. The client plays the
     * completion sound only for a suspicious block, so BrushCompletionListener plays it.
     */
    private void maskCompletionEffect(@NotNull PacketSendEvent event, @NotNull World world) {
        WrapperPlayServerEffect packet = new WrapperPlayServerEffect(event);
        if (packet.getType() != BRUSH_COMPLETE_EVENT) return;

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(world, packet.getPosition());
        if (fake.isEmpty()) return;

        packet.setData(fake.get().getGlobalId());
        event.markForReEncode(true);
    }

    private void maskBlockChange(@NotNull PacketSendEvent event, @NotNull World world) {
        WrapperPlayServerBlockChange packet = new WrapperPlayServerBlockChange(event);
        Vector3i pos = packet.getBlockPosition();

        Optional<WrappedBlockState> fake = packetBrushableManagerImp.get(world, pos);
        if (fake.isEmpty()) return;

        packet.setBlockState(fake.get());
        event.markForReEncode(true);
        checkClueBlock(world, pos);
    }

    /**
     * Two or more changes in one chunk section in one tick reach the client as a single batch - and
     * a search places all its clues in one tick, close together. See {@link BrushableMask}.
     */
    private void maskMultiBlockChange(@NotNull PacketSendEvent event, @NotNull World world) {
        WrapperPlayServerMultiBlockChange packet = new WrapperPlayServerMultiBlockChange(event);
        Vector3i section = packet.getChunkPosition();

        // Batches are common and clues are few: skip the per-entry work for every chunk without one.
        if (packetBrushableManagerImp.getAdaptersInChunk(world.getUID(), section.getX(), section.getZ()).isEmpty()) {
            return;
        }

        List<Vector3i> masked = BrushableMask.maskBatch(
                packet.getBlocks(),
                pos -> packetBrushableManagerImp.get(world, pos)
                        .map(state -> OptionalInt.of(state.getGlobalId()))
                        .orElseGet(OptionalInt::empty));
        if (masked.isEmpty()) return;

        event.markForReEncode(true);
        for (Vector3i pos : masked) {
            checkClueBlock(world, pos);
        }
    }

    /**
     * Reads what happened to a clue's real block, on the main thread. Packets are sent from network
     * threads, where the world must not be read.
     */
    private void checkClueBlock(@NotNull World world, @NotNull Vector3i pos) {
        // One change is sent to everyone watching it, so it arrives here once per viewer. Read the
        // block once: read per viewer, every stroke fired its brushing progress once per viewer.
        BlockPositionDto key = BlockPositionDto.of(world, pos.getX(), pos.getY(), pos.getZ());
        if (!pendingChecks.add(key)) return;

        new BukkitRunnable() {
            @Override
            public void run() {
                pendingChecks.remove(key);

                Optional<PacketBrushableAdapter> adapterOpt = packetBrushableManagerImp.getAdapter(world, pos);
                if (adapterOpt.isEmpty()) return;

                // A clue brushed all the way out is BrushCompletionListener's; by now the block is
                // plain sand, which setProgress passes over.
                setProgress(world.getBlockAt(pos.getX(), pos.getY(), pos.getZ()), adapterOpt.get());
            }
        }.runTask(plugin);
    }

    private void setProgress(@NotNull Block originalBlock, @NotNull PacketBrushableAdapter adapter) {
        if (!(originalBlock.getBlockData() instanceof Brushable brushable)) {
            return;
        }

        // This fires on every dust packet of a block nobody is searching, which is most of them: the
        // adapters of a scene stay registered while it is open.
        if (searches.brusherOf(adapter).isEmpty()) {
            return;
        }

        // Only the dust is shown here. A stroke finds nothing: the clue is found when it comes out,
        // and BrushCompletionListener credits it then. Credited here, a detective who let go halfway
        // was paid for a clue still in the ground.
        packetBrushableManagerImp.setProgress(originalBlock, brushable.getDusted());
    }
}
