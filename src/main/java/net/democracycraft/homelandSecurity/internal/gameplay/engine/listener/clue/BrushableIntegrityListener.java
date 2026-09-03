package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import com.github.retrooper.packetevents.util.Vector3i;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.block.Block;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Keeps brushable blocks exactly where they were buried. Suspicious sand and gravel are gravity
 * blocks: over air - an overhang, a neighbor block broken from under them - they drop as a
 * falling entity, leaving the registered adapter pointing at air, the minigame with an
 * unbrushable clue, and a loose suspicious block landing somewhere below. Pistons and explosions
 * can displace or delete them the same way.
 * <p>
 * Blocked here: starting to fall (which also covers the block below being broken - the resulting
 * fall is this event), being pushed or pulled by a piston, and being destroyed by an explosion.
 * Deliberately untouched: in-place block state updates - the dusted stages of the real block are
 * the only progress signal the brushing pipeline has, so the block must keep updating where it
 * stands.
 * <p>
 * A position counts as ours while its adapter is registered or while the restore journal still
 * tracks it - the journal outlives the adapter by the few ticks between the brushing completion
 * (which converts to plain sand, gravity and all) and the delayed restore. Once restored, the
 * original block returns to normal physics.
 */
public class BrushableIntegrityListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public BrushableIntegrityListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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
        return plugin.getPacketBrushableManager()
                .getAdapter(block.getWorld(), new Vector3i(block.getX(), block.getY(), block.getZ()))
                .isPresent()
                || plugin.getBrushableRestoreJournal().isTracking(block.getLocation());
    }
}
