package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Tells {@link LostClueItems} when the world destroys a clue's item.
 * <p>
 * Read from the server's code for 26.3: an item that ages out is removed as {@code DESPAWN}, one
 * burnt, blown up, pricked or killed as {@code DEATH}, and one that falls out of the world as
 * {@code OUT_OF_WORLD}. Every other cause leaves the item somewhere: picked up by a player or a
 * hopper, merged into another stack, unloaded with its chunk, carried through a portal, or taken
 * back by a search that ended, which unbrushes it itself.
 */
public final class ClueItemLossListener implements Listener {

    private static final @NotNull Set<EntityRemoveEvent.Cause> DESTROYED = EnumSet.of(
            EntityRemoveEvent.Cause.DESPAWN, EntityRemoveEvent.Cause.DEATH, EntityRemoveEvent.Cause.OUT_OF_WORLD);

    private final @NotNull LostClueItems lostClueItems;

    public ClueItemLossListener(@NotNull LostClueItems lostClueItems) {
        this.lostClueItems = lostClueItems;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onItemRemoved(@NotNull EntityRemoveEvent event) {
        // Fired for every entity that leaves the world, so the cheap checks come first.
        if (!(event.getEntity() instanceof Item item) || !DESTROYED.contains(event.getCause())) {
            return;
        }
        Optional<ClueItemMarks> found = ClueItemMarks.of(item.getItemStack());
        if (found.isEmpty()) {
            return;
        }
        ClueItemMarks clue = found.get();
        // Every clue item the plugin hands out names its detective, so an item that names nobody is none of ours.
        clue.brushedBy().ifPresent(brushedBy -> lostClueItems.destroyedFrom(clue.caseId(), clue.clueId(), brushedBy));
    }
}
