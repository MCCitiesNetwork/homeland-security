package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemMarks;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The clues a lost or called-off search takes back, by the detective each one is taken from.
 * <p>
 * A clue item names the detective it came out of the ground for, and the search takes every clue
 * item of its case, whoever's it is: a co-detective may have handed theirs to the searcher. Each is
 * taken back from the detective it names. Taken from the searcher alone, a co-detective's clue
 * stayed brushed with its item gone, and they could never start a search again.
 */
final class CluesTakenBack {

    private final @NotNull UUID caseId;
    private final @NotNull Map<UUID, Set<UUID>> byDetective = new HashMap<>();

    /** @param caseId the case searched: another case's clue items are not taken back */
    CluesTakenBack(@NotNull UUID caseId) {
        this.caseId = caseId;
    }

    /**
     * Notes a clue item taken back, from the detective it names. Every clue item the plugin hands out
     * names one, so an item that names nobody is taken out of the inventory and no clue is un-brushed.
     *
     * @return whether it is a clue item of the case, and so taken back
     */
    boolean addItem(@NotNull ItemStack item) {
        Optional<ClueItemMarks> ofCase = ClueItemMarks.of(item).filter(marks -> marks.caseId().equals(caseId));
        ofCase.ifPresent(marks -> marks.brushedBy().ifPresent(detective -> add(detective, marks.clueId())));
        return ofCase.isPresent();
    }

    /** Notes a clue to take back from this detective. */
    void add(@NotNull UUID detective, @NotNull UUID clueId) {
        byDetective.computeIfAbsent(detective, _ -> new HashSet<>()).add(clueId);
    }

    /** The clues to take back, by the detective each is taken from. */
    @NotNull Map<UUID, Set<UUID>> byDetective() {
        return Map.copyOf(byDetective);
    }
}
