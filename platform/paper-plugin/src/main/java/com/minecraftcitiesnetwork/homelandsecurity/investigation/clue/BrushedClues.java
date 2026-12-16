package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What each detective has brushed out of a case's scene, read off their progress sessions. */
final class BrushedClues {

    private BrushedClues() {
    }

    /**
     * What one detective has of the case's clues, in every claim of theirs: the sessions are read
     * once for both.
     */
    static @NotNull CompletableFuture<Kept> keptBy(
            @NotNull InvestigationProgressManager progress, @NotNull UUID caseId, @NotNull UUID detective) {
        return progress.listSessionsByInvestigation(caseId).thenApply(sessions -> {
            List<InvestigationProgressSessionDto> theirs = sessions.stream()
                    .filter(session -> session.playerId().equals(detective))
                    .toList();
            return new Kept(
                    clues(theirs, InvestigationProgressSessionDto::processedClueIds),
                    clues(theirs, InvestigationProgressSessionDto::scannedClueIds));
        });
    }

    private static @NotNull Set<UUID> clues(
            @NotNull List<InvestigationProgressSessionDto> sessions,
            @NotNull Function<InvestigationProgressSessionDto, Set<UUID>> clues) {
        return sessions.stream().flatMap(session -> clues.apply(session).stream()).collect(Collectors.toSet());
    }

    /**
     * What a detective already has of a case's clues.
     *
     * @param found    the clues they brushed out, the corpse included
     * @param analysed the clues they analysed with the scanner, whose items the analysis used up
     */
    record Kept(@NotNull Set<UUID> found, @NotNull Set<UUID> analysed) {

        /** The clues they brushed out and have not analysed: those whose items they should still have. */
        @NotNull Set<UUID> unanalysed() {
            return found.stream().filter(clueId -> !analysed.contains(clueId)).collect(Collectors.toSet());
        }
    }
}
