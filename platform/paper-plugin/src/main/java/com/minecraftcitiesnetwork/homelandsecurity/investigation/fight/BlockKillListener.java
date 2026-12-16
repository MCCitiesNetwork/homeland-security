package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Learns who is behind a block that hurts somebody: a respawn anchor or a bed set off beside them,
 * an anvil or a dripstone dropped on them.
 * <p>
 * The server names nobody for any of these, so each was a way to kill with no case and no kill
 * counted. This notes who did it as they do it:
 * <ul>
 *   <li>A click on a bed or a respawn anchor, for the tick it may blow up on ({@link SetOffBlasts}).</li>
 *   <li>Placing an anvil or a dripstone, or breaking a block, and what then starts to fall in that
 *       column within a few ticks ({@link DroppedBlocks}): the falling block is marked with whoever did it, and
 *       {@link WhoAnswers} reads the mark when it lands on somebody. The mark is on the block as it
 *       falls, and goes with it when it lands.</li>
 * </ul>
 * What a piston, redstone or an explosion drops is nobody's, as TNT set off by redstone is. So is
 * an anvil left resting until somebody else removes what holds it up long after: only whoever made
 * it fall answers for it.
 * <p>
 * A falling block is seen as it starts to fall through {@link EntitySpawnEvent}, the broadest event
 * there is: it fires for every creature, item and arrow on the server. On purpose, since no narrower
 * event names a falling block as it starts; the handler asks whether it is one first, which costs
 * nothing.
 */
public final class BlockKillListener implements Listener {

    private final @NotNull SetOffBlasts setOffBlasts;
    private final @NotNull DroppedBlocks droppedBlocks;

    public BlockKillListener(@NotNull SetOffBlasts setOffBlasts, @NotNull DroppedBlocks droppedBlocks) {
        this.setOffBlasts = Objects.requireNonNull(setOffBlasts, "setOffBlasts");
        this.droppedBlocks = Objects.requireNonNull(droppedBlocks, "droppedBlocks");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(@NotNull PlayerInteractEvent event) {
        // A click a protection plugin refused used no block, so it set nothing off.
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked != null && (clicked.getType() == Material.RESPAWN_ANCHOR || Tag.BEDS.isTagged(clicked.getType()))) {
            setOffBlasts.clicked(event.getPlayer().getUniqueId(), clicked.getX(), clicked.getY(), clicked.getZ());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(@NotNull BlockPlaceEvent event) {
        if (hurtsWhenItFalls(event.getBlockPlaced().getType())) {
            note(event.getBlockPlaced(), event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        // Whatever it held up: an anvil standing on it, with sand or gravel between perhaps, or a
        // dripstone hanging from it. Nearly every block broken holds up neither, and is not noted.
        Block broken = event.getBlock();
        Material above = broken.getRelative(BlockFace.UP).getType();
        if (hurtsWhenItFalls(above) || above.hasGravity()
                || broken.getRelative(BlockFace.DOWN).getType() == Material.POINTED_DRIPSTONE) {
            note(broken, event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(@NotNull EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof FallingBlock falling) || !hurtsWhenItFalls(falling.getBlockData().getMaterial())) {
            return;
        }
        Block from = falling.getLocation().getBlock();
        droppedBlocks.droppedBy(from.getWorld().getUID(), from.getX(), from.getZ()).ifPresent(player ->
                falling.getPersistentDataContainer().set(WhoAnswers.DROPPED_BY, PersistentDataType.STRING, player.toString()));
    }

    private void note(@NotNull Block block, @NotNull Player player) {
        droppedBlocks.touched(block.getWorld().getUID(), block.getX(), block.getZ(), player.getUniqueId());
    }

    private static boolean hurtsWhenItFalls(@NotNull Material material) {
        return material == Material.POINTED_DRIPSTONE || Tag.ANVIL.isTagged(material);
    }
}
