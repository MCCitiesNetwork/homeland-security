package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A clue whose item the world destroyed is no longer brushed out, so the next search of its case
 * buries it again.
 * <p>
 * A search begun again does not bury a clue its detective already brushed out: the item is real, and
 * one put in a chest would otherwise be handed out a second time. So a clue whose item burnt,
 * despawned or fell out of the world stayed found with nothing to show for it, and a case whose
 * every clue went that way had no evidence left to find. Only a loss the server reports is counted:
 * an item in a chest is still there, and a clue taken for lost that is not would be a second copy.
 * <p>
 * Whether the clue is taken back now, left to a running search, or kept by a case whose search was
 * won is {@link ClueTakeBacks}' to decide.
 */
public final class LostClueItems {

    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull ClueTakeBacks takeBacks;

    public LostClueItems(@NotNull Supplier<InvestigationManager> investigationManager, @NotNull ClueTakeBacks takeBacks) {
        this.investigationManager = investigationManager;
        this.takeBacks = takeBacks;
    }

    /**
     * A clue's item that names the detective it came out for was destroyed. It is no longer brushed
     * for them.
     *
     * @param caseId    the case the clue belongs to
     * @param clueId    the clue
     * @param brushedBy the detective the item names
     */
    public void destroyedFrom(@NotNull UUID caseId, @NotNull UUID clueId, @NotNull UUID brushedBy) {
        investigationManager.get().getInvestigation(caseId)
                .ifPresent(investigation -> takeBacks.takeBack(investigation, brushedBy, Set.of(clueId)));
    }
}
