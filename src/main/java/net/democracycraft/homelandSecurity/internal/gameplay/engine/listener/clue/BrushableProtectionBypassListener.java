package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import com.github.retrooper.packetevents.util.Vector3i;
import com.sk89q.worldguard.bukkit.event.DelegateEvent;
import com.sk89q.worldguard.bukkit.event.block.BreakBlockEvent;
import com.sk89q.worldguard.bukkit.event.block.PlaceBlockEvent;
import com.sk89q.worldguard.bukkit.event.block.UseBlockEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Lets a detective brush their own minigame's clues inside regions whose protection would deny it.
 * <p>
 * Protection touches brushing at two moments. The initial right-click arrives as a use and a build
 * action; and every stroke that changes the block - each new stage, and the last one that turns it
 * to sand - is reported as the detective changing the block. A refused change undoes the stroke,
 * which is why an unprotected brush works but the clue never comes out inside a region.
 * <p>
 * WorldGuard is handled at its own abstraction: its region listeners skip any internal event that
 * arrives pre-allowed, so marking the use, place and break events allowed at lowest (before
 * WorldGuard's own handlers at normal) means it neither denies nor sends its deny message. Two
 * generic Bukkit-level handlers cover any other protection plugin: re-allowing the interact
 * results, and un-cancelling the block change.
 * <p>
 * Every path shares one gate, and anything outside it - another player's brushable, a natural
 * archeology site, a paused minigame, a pickaxe instead of a brush - is left exactly as the
 * protection plugins decided. This listener never denies anything itself.
 */
public class BrushableProtectionBypassListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public BrushableProtectionBypassListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    // WorldGuard internal events: pre-allow, which also suppresses the deny message

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldGuardUseBlock(@NotNull UseBlockEvent event) {
        preAllowOwnBrushables(event, event.getBlocks());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldGuardPlaceBlock(@NotNull PlaceBlockEvent event) {
        preAllowOwnBrushables(event, event.getBlocks());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldGuardBreakBlock(@NotNull BreakBlockEvent event) {
        preAllowOwnBrushables(event, event.getBlocks());
    }

    private void preAllowOwnBrushables(@NotNull DelegateEvent event, @NotNull List<Block> blocks) {
        Player player = event.getCause().getFirstPlayer();
        if (player == null || blocks.isEmpty()) {
            return;
        }

        // Every block of the event must be sanctioned - a mixed event stays with the protection.
        for (Block block : blocks) {
            if (!isSanctionedBrushing(player, block)) {
                return;
            }
        }

        event.setAllowed(true);
    }


    // Bukkit-level fallbacks for protection plugins other than WorldGuard

    // ignoreCancelled stays false on purpose: a DENY result reads as canceled, and those denied
    // events are precisely the ones this handler exists to see.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBrushInteract(@NotNull PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!isSanctionedBrushing(event.getPlayer(), event.getClickedBlock())) {
            return;
        }

        event.setUseInteractedBlock(Event.Result.ALLOW);
        event.setUseItemInHand(Event.Result.ALLOW);
    }

    /**
     * A stroke changing the block. Paper 1.21.8 reports each stage and the final turn to sand as
     * the brushing player changing the block; this used to listen for a block break, which Paper
     * no longer fires for brushing.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBrushChangesBlock(@NotNull EntityChangeBlockEvent event) {
        if (!event.isCancelled()) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!isSanctionedBrushing(player, event.getBlock())) {
            return;
        }

        event.setCancelled(false);
    }

    /**
     * Whether this exact action is the sanctioned shape: a brush in hand, on a registered
     * brushable, owned by this player's running clue-capture minigame, held by a detective.
     */
    private boolean isSanctionedBrushing(@NotNull Player player, @Nullable Block block) {
        if (block == null) {
            return false;
        }

        if (player.getInventory().getItemInMainHand().getType() != Material.BRUSH
                && player.getInventory().getItemInOffHand().getType() != Material.BRUSH) {
            return false;
        }

        var adapter = plugin.getPacketBrushableManager()
                .getAdapter(block.getWorld(), new Vector3i(block.getX(), block.getY(), block.getZ()))
                .orElse(null);
        if (adapter == null) {
            return false;
        }

        if (!(plugin.getMinigameManager().getMinigameByPlayer(player)
                instanceof MurderClueCaptureMinigame minigame)) {
            return false;
        }
        if (minigame.getState() != MinigameState.RUNNING) {
            return false;
        }

        // The brushable must belong to this player's own minigame - a detective mid-minigame gets
        // no pass on any other scene's blocks.
        boolean ownBrushable = minigame.getInvestigation()
                .getCrimeScene()
                .map(scene -> scene.isBrushable(adapter))
                .orElse(false);
        if (!ownBrushable) {
            return false;
        }

        return HomelandSecurityPermission.DETECTIVE.has(player);
    }
}
