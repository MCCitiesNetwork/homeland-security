package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Takes brushed-out clues back from a detective, from outside a search: an item the world destroyed,
 * or staff clearing what a detective brushed out. The one place that decides whether a take-back
 * happens now.
 * <p>
 * Nothing is taken back from a case whose search was won: it can never be searched again, so a
 * take-back only took points off it. And nothing is taken back while a search of the case runs: that
 * search counts the clue, and is told instead, and takes it back only if it is lost or called off.
 * A search takes its own clues back through {@link InvestigationAccessHelper#revokeBrushClues}.
 */
public final class ClueTakeBacks {

    /** What a take-back of a case's brushed clues does. */
    public enum TakeBack {
        /** Nothing: the case's search was won. */
        SEARCH_WON,
        /** A search of the case runs: it is told of the clues, and takes them back only if it is lost or called off. */
        SEARCH_RUNNING,
        /** The clues are taken back now. */
        TAKEN_BACK
    }

    private final @NotNull Supplier<InvestigationProgressManager> progressManager;
    private final @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper;
    private final @NotNull Supplier<MinigameManager> minigameManager;

    public ClueTakeBacks(@NotNull Supplier<InvestigationProgressManager> progressManager,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper,
            @NotNull Supplier<MinigameManager> minigameManager) {
        this.progressManager = progressManager;
        this.investigationAccessHelper = investigationAccessHelper;
        this.minigameManager = minigameManager;
    }

    /** What a take-back of this case's clues would do now, without doing it. */
    public @NotNull TakeBack now(@NotNull Investigation<?, ?> investigation) {
        if (InvestigationAccessHelper.isSearchWon(investigation.status())) {
            return TakeBack.SEARCH_WON;
        }
        return runningSearch(investigation).isPresent() ? TakeBack.SEARCH_RUNNING : TakeBack.TAKEN_BACK;
    }

    /**
     * Takes these clues back from the detective, hands them to the running search of the case, or
     * does nothing once its search was won.
     *
     * @param detective who brushed them out
     * @param clueIds   the clues
     * @return what was done, once it is done
     */
    public @NotNull CompletableFuture<TakeBack> takeBack(
            @NotNull Investigation<?, ?> investigation, @NotNull UUID detective, @NotNull Set<UUID> clueIds) {
        if (InvestigationAccessHelper.isSearchWon(investigation.status())) {
            return CompletableFuture.completedFuture(TakeBack.SEARCH_WON);
        }
        Optional<MurderClueCaptureMinigame> running = runningSearch(investigation);
        if (running.isPresent()) {
            clueIds.forEach(clueId -> running.get().clueItemLost(detective, clueId));
            return CompletableFuture.completedFuture(TakeBack.SEARCH_RUNNING);
        }
        return investigationAccessHelper.get().revokeBrushClues(detective, investigation, clueIds)
                .thenApply(_ -> TakeBack.TAKEN_BACK);
    }

    /**
     * The item clues of the case the detective brushed out, in every claim of theirs, and has not
     * analysed: those a take-back would bury again. The corpse is never among them.
     */
    public @NotNull CompletableFuture<Set<UUID>> unanalysedItemClues(
            @NotNull Investigation<?, ?> investigation, @NotNull UUID detective) {
        Set<UUID> itemClues = investigation.clues().stream()
                .filter(ItemClue.class::isInstance)
                .map(Clue::uniqueIdentifier)
                .collect(Collectors.toSet());
        return BrushedClues.keptBy(progressManager.get(), investigation.uniqueIdentifier(), detective)
                .thenApply(kept -> kept.unanalysed().stream()
                        .filter(itemClues::contains)
                        .collect(Collectors.toSet()));
    }

    private @NotNull Optional<MurderClueCaptureMinigame> runningSearch(@NotNull Investigation<?, ?> investigation) {
        return MurderClueCaptureMinigame.activeFor(minigameManager.get(), investigation);
    }
}
