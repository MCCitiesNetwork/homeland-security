package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.github.retrooper.packetevents.util.Vector3i;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.BrushableClueRevealEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueBrushEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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
public final class BrushCompletionListener implements Listener {

    /** Vanilla's reach for a player's brush, for the rare entity without the attribute. */
    private static final double DEFAULT_REACH = 4.5;

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<PacketBrushableManager> packetBrushableManager;
    private final @NotNull BrushableSearches searches;
    private final @NotNull EventPublisher events;

    /**
     * Each clue brushed out this tick, by its id, with the searcher it goes to. Vanilla drops the item
     * just after the block turns, on the same tick, and the drop is told who may pick it up.
     */
    private final @NotNull Map<UUID, UUID> droppingTo = new HashMap<>();

    public BrushCompletionListener(@NotNull Plugin plugin, @NotNull Supplier<MinigameManager> minigameManager,
            @NotNull Supplier<PacketBrushableManager> packetBrushableManager, @NotNull EventPublisher events) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.packetBrushableManager = packetBrushableManager;
        this.searches = new BrushableSearches(minigameManager);
        this.events = Objects.requireNonNull(events, "events");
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

        Optional<PacketBrushableAdapter> adapterOpt = packetBrushableManager.get()
                .getAdapter(block.getWorld(), new Vector3i(block.getX(), block.getY(), block.getZ()));
        if (adapterOpt.isEmpty()) {
            return;
        }
        PacketBrushableAdapter adapter = adapterOpt.get();

        if (event.getBlockData() instanceof Brushable next) {
            // A new stage. The first stroke of a session decides the face, as vanilla's does. Vanilla
            // writes the stage after this returns, and the display spawns from that write on a later
            // tick, so it always comes out of the face set here.
            if (next.getDusted() > 0 && !adapter.animator().isSpawned()) {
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
        adapter.animator().setBrushedFace(hit.getHitBlockFace());
    }

    /**
     * The clue is out of the ground: this is where it is found. The searcher is credited with it and
     * the search counts it, both here and nowhere else. Brushing only the dust off finds nothing.
     */
    private void onBrushedOut(@NotNull Block block, @NotNull PacketBrushableAdapter adapter) {
        if (adapter.isRevealed()) {
            return;
        }
        adapter.setRevealed(true);

        // Vanilla's item takes over from the display this tick.
        adapter.animator().remove();

        // The client plays this itself only for a suspicious block, and every player is shown the
        // block the clue replaced - see BrushablePacketListener.maskCompletionEffect.
        Location location = block.getLocation();
        block.getWorld().playSound(location.toCenterLocation(), Sound.ITEM_BRUSH_BRUSHING_SAND_COMPLETE,
                SoundCategory.PLAYERS, 1.0f, 1.0f);

        found(adapter, location);
    }

    /** Hands a clue that has just come out of the ground to its searcher. */
    void found(@NotNull PacketBrushableAdapter adapter, @NotNull Location location) {
        // BrushableIntegrityListener refuses every stroke but the searcher's, so whoever brushed it
        // out is the searcher. A searcher means the clue's case was found, so the three are all a
        // find needs.
        Optional<Find> find = searches.owningInvestigation(adapter).flatMap(investigation -> searches.searcher(investigation)
                .flatMap(searcher -> adapter.clue().map(clue -> new Find(searcher, clue, investigation))));
        find.ifPresent(found -> droppingTo.put(found.clueId(), found.searcher().getUniqueId()));

        // Next tick, once vanilla has finished: it turns the block to sand after this event returns,
        // and would write that sand over any restore made before then. The reveal is one such
        // restore - collecting the last clue ends the search, which puts back every block at once.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            find.ifPresent(found -> {
                droppingTo.remove(found.clueId());
                // The search may have ended in the tick between the find and now (a timeout, a
                // cancel): its clue is gone with it, so nothing is paid or counted for it.
                if (!stillSearchedBy(adapter, found.searcher())) {
                    return;
                }
                // Paid first, then counted: the count can end the search.
                events.publish(new ClueBrushEvent(found.searcher(), found.clue(), found.investigation()));
                events.publish(new BrushableClueRevealEvent(found.searcher(), adapter, location));
            });
            packetBrushableManager.get().removeAdapter(adapter);
        });
    }

    /**
     * Whether the search the clue came out in is still on. A paused one still is: the last stroke
     * was taken while it ran, vanilla has dropped the item, and the clue is paid and counted as
     * the item says. A pause stops the next stroke, not this one.
     */
    private boolean stillSearchedBy(@NotNull PacketBrushableAdapter adapter, @NotNull Player searcher) {
        return searches.searchOf(adapter)
                .filter(current -> current.player().getUniqueId().equals(searcher.getUniqueId()))
                .isPresent();
    }

    /** A clue out of the ground: who searched for it, and the case it belongs to. */
    private record Find(@NotNull Player searcher, @NotNull Clue<?> clue, @NotNull Investigation<?, ?> investigation) {

        @NotNull UUID clueId() {
            return clue.uniqueIdentifier();
        }
    }

    /**
     * The item a clue drops is the searcher's alone to pick up. It pops out of the face they brushed,
     * and anybody standing nearer used to walk off with it.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClueDropped(@NotNull ItemSpawnEvent event) {
        if (droppingTo.isEmpty()) {
            return;
        }
        Item item = event.getEntity();
        ItemStack stack = item.getItemStack();
        Optional<UUID> searcher = ClueItemMarks.of(stack).flatMap(marks -> Optional.ofNullable(droppingTo.get(marks.clueId())));
        if (searcher.isEmpty()) {
            return;
        }
        item.setOwner(searcher.get());
        // Named on the item itself, so its loss is charged to them wherever it goes.
        ClueItemMarks.stampBrushedBy(stack, searcher.get());
        item.setItemStack(stack);
    }
}
