package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import com.github.retrooper.packetevents.util.Vector3i;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.BrushableClueRevealEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * Finishes brushing a clue out when vanilla does, and aims its item at the face being brushed.
 * <p>
 * Paper reports every change brushing makes to a suspicious block as the brushing entity changing
 * it: each new stage, and on the tenth stroke the block turning to sand, just before vanilla drops
 * the block's item from the brushed face. It is the one place that knows, on the main thread, who
 * is brushing and when the item actually comes out.
 * <p>
 * The item that drops is the clue: the block holds exactly one (see
 * {@code PacketBrushableAdapterImp.apply}), and vanilla's drop is the pop out of the brushed face
 * that the search used to fake by dropping its own copy above the block.
 */
public class BrushCompletionListener implements Listener {

    /** Vanilla's reach for a player's brush, for the rare entity without the attribute. */
    private static final double DEFAULT_REACH = 4.5;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull BrushableSearches searches;

    public BrushCompletionListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.searches = new BrushableSearches(plugin);
    }

    // Monitor, and only once nothing refused it: a cancelled change is a stroke vanilla undid.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBrushingChangesBlock(@NotNull EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof LivingEntity brusher)) {
            return;
        }
        // Fired for every entity that changes a block - sheep, endermen, trampled farmland - so the
        // type is checked before anything that allocates.
        Block block = event.getBlock();
        Material type = block.getType();
        if (type != Material.SUSPICIOUS_SAND && type != Material.SUSPICIOUS_GRAVEL) {
            return;
        }

        Optional<PacketBrushableAdapter> adapterOpt = plugin.getPacketBrushableManager()
                .getAdapter(block.getWorld(), new Vector3i(block.getX(), block.getY(), block.getZ()));
        if (adapterOpt.isEmpty()) {
            return;
        }
        PacketBrushableAdapter adapter = adapterOpt.get();

        if (event.getBlockData() instanceof Brushable next) {
            // A new stage. The first stroke of a session decides the face, as vanilla's does. Vanilla
            // writes the stage after this returns, and the display spawns from that write on a later
            // tick, so it always comes out of the face set here.
            if (next.getDusted() > 0 && !adapter.getAnimator().isSpawned()) {
                aimAtBrushedFace(brusher, block, adapter);
            }
            return;
        }

        onBrushedOut(block, adapter);
    }

    /**
     * The face the brusher is looking at, found the way vanilla's brush finds it: a ray from the
     * eyes, as far as they can reach. Bukkit does not expose the face vanilla stored.
     */
    private void aimAtBrushedFace(@NotNull LivingEntity brusher, @NotNull Block block, @NotNull PacketBrushableAdapter adapter) {
        AttributeInstance reach = brusher.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
        double distance = reach != null ? reach.getValue() : DEFAULT_REACH;

        RayTraceResult hit = brusher.rayTraceBlocks(distance, FluidCollisionMode.NEVER);
        if (hit == null || !block.equals(hit.getHitBlock()) || hit.getHitBlockFace() == null) {
            return;
        }
        adapter.getAnimator().setBrushedFace(hit.getHitBlockFace());
    }

    private void onBrushedOut(@NotNull Block block, @NotNull PacketBrushableAdapter adapter) {
        if (adapter.isRevealed()) {
            return;
        }
        adapter.setRevealed(true);

        // Vanilla's item takes over from the display this tick.
        adapter.getAnimator().remove();

        // The client plays this itself only for a suspicious block, and every player is shown the
        // block the clue replaced - see BrushablePacketListener.maskCompletionEffect.
        Location location = block.getLocation();
        block.getWorld().playSound(location.toCenterLocation(), Sound.ITEM_BRUSH_BRUSHING_SAND_COMPLETE,
                SoundCategory.PLAYERS, 1.0f, 1.0f);

        // Next tick, once vanilla has finished: it turns the block to sand after this event returns,
        // and would write that sand over any restore made before then. The reveal is one such
        // restore - collecting the last clue ends the search, which puts back every block at once.
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Credited to whoever runs the case's search, as brushing progress is.
            searches.owningInvestigation(adapter)
                    .flatMap(searches::searcher)
                    .ifPresent(searcher -> new BrushableClueRevealEvent(searcher, adapter, location).callEvent());

            plugin.getPacketBrushableManager().removeAdapter(adapter);
        });
    }
}
