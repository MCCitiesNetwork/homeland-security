package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.BlockPositionDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueBrushEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.BrushableMask;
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

public class BrushablePacketListener extends PacketListenerAbstract {

    private final HomelandSecurity plugin;
    private final PacketBrushableManager packetBrushableManagerImp;
    private final BrushableSearches searches;

    /** Vanilla's level event for a brushed block giving up its item: dust particles and a sound. */
    private static final int BRUSH_COMPLETE_EVENT = 3008;

    /** Clue blocks already queued for a read on the next tick. */
    private final Set<BlockPositionDto> pendingChecks = ConcurrentHashMap.newKeySet();

    public BrushablePacketListener(@NotNull HomelandSecurity plugin, @NotNull PacketBrushableManager brushableManager) {
        super(PacketListenerPriority.HIGH);
        this.plugin = plugin;
        this.packetBrushableManagerImp = brushableManager;
        this.searches = new BrushableSearches(plugin);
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

        int dustedStage = brushable.getDusted();
        int maxDusted = brushable.getMaximumDusted();

        // Both of these fire on every dust packet of a block nobody is searching, which is most of
        // them: the adapters of a scene stay registered while it is open.
        Optional<Investigation<?, ?>> investigationOpt = searches.owningInvestigation(adapter);
        if (investigationOpt.isEmpty()) {
            return;
        }
        var relatedInvestigation = investigationOpt.get();

        Optional<Player> playerOpt = searches.searcher(relatedInvestigation);
        if (playerOpt.isEmpty()) {
            return;
        }
        var player = playerOpt.get();

        packetBrushableManagerImp.setProgress(originalBlock, dustedStage);

        // The last stage is not the reveal. Vanilla brushes on past it for four more strokes before
        // the item comes out, and revealing here cut the animation off two seconds early; the reveal
        // waits for the block to turn, in BrushCompletionListener.
        if (dustedStage > 0 && dustedStage < maxDusted) {
            this.fireBrushProgress(adapter, player);
        }
    }

    private void fireBrushProgress(@NotNull PacketBrushableAdapter adapter, @NotNull Player player) {
        Optional<Clue<?>> clueOpt = adapter.getClue();
        Optional<Investigation<?, ?>> investigationOpt = adapter.getInvestigation();

        if (clueOpt.isEmpty() || investigationOpt.isEmpty()) {
            return;
        }

        new ClueBrushEvent(player, clueOpt.get(), investigationOpt.get()).callEvent();
    }
}
