package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemMarks;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Finds the evidence a detective is carrying.
 * <p>
 * A clue item names its case and itself in its persistent data; both are looked back up against
 * the live investigation, so an item whose case has since gone is simply not evidence any more.
 */
public final class InventoryClues {

    /** One carried clue, paired with the case that owns it. */
    public record Carried(@NotNull ItemClue clue, @NotNull UUID investigationId) {}

    private InventoryClues() {
    }

    public static @NotNull List<Carried> carriedBy(
            @NotNull Supplier<InvestigationManager> investigationManager, @NotNull Player player) {
        return Stream.of(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .flatMap(item -> ClueItemMarks.of(item).stream())
                .flatMap(marks -> carried(investigationManager, marks).stream())
                .toList();
    }

    /** The clue an item's marks name, while its case is still live. */
    private static @NotNull Optional<Carried> carried(
            @NotNull Supplier<InvestigationManager> investigationManager, @NotNull ClueItemMarks marks) {
        return investigationManager.get().getInvestigation(marks.caseId())
                .flatMap(investigation -> investigation.clueManager().getCluesByType(ItemClue.class).stream()
                        .filter(clue -> clue.uniqueIdentifier().equals(marks.clueId()))
                        .findFirst())
                .map(clue -> new Carried(clue, marks.caseId()));
    }
}
