package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * Keeps brushable blocks exactly where they were buried. Suspicious sand and gravel are gravity
 * blocks: over air - an overhang, a neighbor block broken from under them - they drop as a
 * falling entity, leaving the registered adapter pointing at air, the minigame with an
 * unbrushable clue, and a loose suspicious block landing somewhere below. Pistons and explosions
 * can displace or delete them the same way.
 * <p>
 * Blocked here: starting to fall (which also covers the block below being broken - the resulting
 * fall is this event), being pushed or pulled by a piston, being destroyed by an explosion, and
 * being broken by a player. Broken with a pickaxe, a clue was lost for the rest of the search.
 * <p>
 * Nor may anybody but the searcher brush one. Only the detective running the case's search is
 * looking for its clues, is credited with them and carries them on to the analysis. Anybody else
 * brushing one out took the item, and the detective was told they had recovered it and paid for it.
 * Their right-click does not start the brush, and every stroke they make is refused, so the block
 * stays exactly as it was and nothing drops.
 * Deliberately untouched: in-place block state updates - the dusted stages of the real block are
 * the only progress signal the brushing pipeline has, so the block must keep updating where it
 * stands.
 * <p>
 * A position counts as ours while its adapter is registered. That covers the tick between the
 * brushing completion (which converts to plain sand, gravity and all) and the restore, since the
 * adapter is unregistered only as its block is put back. Once restored, the original block
 * returns to normal physics.
 */
public final class BrushableIntegrityListener implements Listener {

    private final @NotNull Supplier<PacketBrushableManager> packetBrushableManager;
    private final @NotNull BrushableSearches searches;

    public BrushableIntegrityListener(@NotNull Supplier<PacketBrushableManager> packetBrushableManager,
            @NotNull Supplier<MinigameManager> minigameManager) {
        this.packetBrushableManager = packetBrushableManager;
        this.searches = new BrushableSearches(minigameManager);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        if (isOurs(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    /**
     * A right-click with a brush is what starts brushing. Refused for anybody but the searcher, so
     * the brush does not start.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onBrushStart(@NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getItem() == null
                || event.getItem().getType() != Material.BRUSH) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block != null && mayNotBrush(event.getPlayer(), block)) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    /**
     * Each stroke, and the last one that turns the block to sand and drops its item, is the brusher
     * changing the block. Refused, the stroke is undone. This is the guard that holds: the
     * right-click is only the start of it.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBrushStroke(@NotNull EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof LivingEntity brusher)) {
            return;
        }
        Material type = event.getBlock().getType();
        if (type != Material.SUSPICIOUS_SAND && type != Material.SUSPICIOUS_GRAVEL) {
            return;
        }
        if (mayNotBrush(brusher, event.getBlock())) {
            event.setCancelled(true);
        }
    }

    /** Whether this is a clue of ours and the brusher is not the one searching for it. */
    private boolean mayNotBrush(@NotNull LivingEntity brusher, @NotNull Block block) {
        return adapterAt(block)
                .map(adapter -> searches.brusherOf(adapter)
                        .map(searcher -> !searcher.getUniqueId().equals(brusher.getUniqueId()))
                        .orElse(true))
                .orElse(false);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBrushableStartFalling(@NotNull EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof FallingBlock)) {
            return;
        }
        if (isOurs(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(@NotNull BlockPistonExtendEvent event) {
        if (movesOurs(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(@NotNull BlockPistonRetractEvent event) {
        if (movesOurs(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(@NotNull EntityExplodeEvent event) {
        event.blockList().removeIf(this::isOurs);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(@NotNull BlockExplodeEvent event) {
        event.blockList().removeIf(this::isOurs);
    }

    private boolean movesOurs(@NotNull List<Block> moved) {
        for (Block block : moved) {
            if (isOurs(block)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOurs(@NotNull Block block) {
        return adapterAt(block).isPresent();
    }

    private @NotNull Optional<PacketBrushableAdapter> adapterAt(@NotNull Block block) {
        return packetBrushableManager.get()
                .getAdapter(block.getWorld(), new Vector3i(block.getX(), block.getY(), block.getZ()));
    }
}
