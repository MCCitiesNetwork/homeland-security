package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Which clues a search that staff end as won still owes the detective.
 */
final class ForcedWinClues {

    private ForcedWinClues() {
    }

    /**
     * The ids of the clues whose block has been brushed open. Vanilla is dropping each of them, and
     * the search collects it on the next tick.
     *
     * @param adapters the scene's brushable blocks
     */
    static @NotNull Set<UUID> revealedClueIds(@NotNull Collection<? extends BrushableAdapter> adapters) {
        return adapters.stream()
                .filter(PacketBrushableAdapter.class::isInstance)
                .map(PacketBrushableAdapter.class::cast)
                .filter(PacketBrushableAdapter::isRevealed)
                .flatMap(adapter -> adapter.clue().stream())
                .map(Clue::uniqueIdentifier)
                .collect(Collectors.toSet());
    }

    /**
     * The tracked clues not yet collected and not already being brushed out. A clue whose block is
     * revealed is on its way to the detective by the brushing path: the reveal marks it at once and
     * the collection lands on the next tick, so it still reads as not collected for that tick, and
     * handing it over as well gives the detective two.
     *
     * @param tracked           every clue the search tracks
     * @param completed         whether the search has already collected a clue
     * @param revealedClueIds   the ids of the clues whose block has been revealed
     */
    static @NotNull List<Clue<?>> owed(
            @NotNull Collection<Clue<?>> tracked,
            @NotNull Predicate<Clue<?>> completed,
            @NotNull Set<UUID> revealedClueIds) {
        return tracked.stream()
                .filter(completed.negate())
                .filter(clue -> !revealedClueIds.contains(clue.uniqueIdentifier()))
                .toList();
    }
}
