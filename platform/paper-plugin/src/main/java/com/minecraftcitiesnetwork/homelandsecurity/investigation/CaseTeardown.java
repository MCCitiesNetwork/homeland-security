package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;

/**
 * Takes a case out of the world, and deletes its rows. A delete does both; a void tears the case
 * down and keeps its rows. One class for both, so the two cannot drift apart.
 */
public final class CaseTeardown {

    /** How long after the delete the zombie sweep runs. */
    private static final @NotNull Duration ZOMBIE_SWEEP_DELAY = Duration.ofSeconds(5);

    private final @NotNull MinigameManager minigames;
    private final @NotNull CrimeSceneManager scenes;
    private final @NotNull EmergencyManager emergencies;
    private final @NotNull InvestigationProgressManager progress;
    private final @NotNull Supplier<HomelandDatabase> database;
    private final @NotNull Logger logger;

    /**
     * @param database the database, read at each delete: it starts after this is built
     */
    public CaseTeardown(@NotNull MinigameManager minigames,
                        @NotNull CrimeSceneManager scenes,
                        @NotNull EmergencyManager emergencies,
                        @NotNull InvestigationProgressManager progress,
                        @NotNull Supplier<HomelandDatabase> database,
                        @NotNull Logger logger) {
        this.minigames = Objects.requireNonNull(minigames, "minigames");
        this.scenes = Objects.requireNonNull(scenes, "scenes");
        this.emergencies = Objects.requireNonNull(emergencies, "emergencies");
        this.progress = Objects.requireNonNull(progress, "progress");
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Removes the case's minigame, scene, corpse NPC, emergency reports and progress sessions.
     * Progress sessions go too: they are a detective's working state on a case that is out of
     * play, not evidence of how anyone died. Main thread.
     */
    public void tearDown(@NotNull Investigation<?, ?> investigation) {
        UUID investigationId = investigation.uniqueIdentifier();

        for (var minigame : minigames.allMinigames()) {
            if (minigame instanceof MurderClueCaptureMinigame clueMinigame
                    && clueMinigame.investigation().uniqueIdentifier().equals(investigationId)) {
                clueMinigame.cancel();
            }
        }

        // Scene teardown: borders and clue displays hidden, brushables disposed (world blocks
        // restored, item displays and animators removed), scene dropped from every index.
        scenes.deactivateScene(investigationId);

        // The corpse NPC: despawned for everyone and removed from the NPC registry, so a later
        // chunk load cannot resurrect it.
        if (investigation instanceof MurderInvestigation murderInvestigation) {
            try {
                murderInvestigation.corpse().destroy();
            } catch (Exception corpseGone) {
                // A corpse that never spawned or already died must not block the teardown.
            }
        }

        // Emergency reports and progress sessions of the case.
        emergencies.removeReportsByInvestigation(investigationId)
                .exceptionally(ex -> {
                    logDeleteFailure("emergency reports", investigationId, ex);
                    return null;
                });
        progress.deleteAllProgressForInvestigation(investigationId)
                .exceptionally(ex -> {
                    logDeleteFailure("progress sessions", investigationId, ex);
                    return null;
                });
    }

    /**
     * Deletes the case's rows. Deleting the base row cascades over the murder subtype, fights,
     * attacks, item and corpse clues, and detective assignments through their foreign keys.
     * <p>
     * Once the delete succeeds, a second one runs a few seconds later: a save chain already past
     * the tombstone check when the delete ran can have re-inserted the base row in between. That
     * sweep is not part of the returned future; finding nothing is the normal case.
     *
     * @return completes when the first delete commits, or fails with its error
     */
    public @NotNull CompletableFuture<Void> deleteRows(@NotNull UUID caseId) {
        return deleteBaseRow(caseId).thenRun(() -> scheduleZombieSweep(caseId));
    }

    private void scheduleZombieSweep(@NotNull UUID caseId) {
        // Only a delay before more database work, so no Bukkit scheduler and no main thread: the
        // sweep waits on the database's own executor. Closing the database at shutdown fails a
        // sweep still waiting, so nothing outlives the plugin.
        database.get().after(ZOMBIE_SWEEP_DELAY)
                .thenCompose(_ -> deleteBaseRow(caseId))
                // A sweep the stop cut short is no failure: the row is already deleted, and the sweep
                // only looks for a straggling save bringing it back. It used to be logged as one at
                // every stop that came within the delay of a deleted case.
                .exceptionally(ex -> {
                    if (!(Failures.unwrap(ex) instanceof CancellationException)) {
                        logDeleteFailure("zombie sweep", caseId, ex);
                    }
                    return null;
                });
    }

    private @NotNull CompletableFuture<Void> deleteBaseRow(@NotNull UUID caseId) {
        return database.get()
                .update(InvestigationMapper.class, mapper -> mapper.deleteById(caseId));
    }

    private void logDeleteFailure(@NotNull String what, @NotNull UUID investigationId, @NotNull Throwable throwable) {
        StyledLog.warn(logger, "Investigations", "Failed to delete " + what + " of investigation " + investigationId, throwable);
    }
}
