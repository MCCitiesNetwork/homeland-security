package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manager that centralizes player progression for investigations (points, clues, sessions).
 */
public interface InvestigationProgressManager {

    @NotNull
    CompletableFuture<InvestigationProgressSessionDto> startSession(@NotNull UUID investigationId, @NotNull UUID playerId);

    @NotNull
    CompletableFuture<Optional<InvestigationProgressSessionDto>> getSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Optional<InvestigationProgressSessionDto>> getActiveSession(@NotNull UUID investigationId, @NotNull UUID playerId);

    @NotNull
    CompletableFuture<Integer> getPoints(@NotNull UUID investigationId);

    @NotNull
    CompletableFuture<Integer> getPoints(@NotNull UUID investigationId, @NotNull UUID playerId);

    @NotNull
    CompletableFuture<Integer> getClues(@NotNull UUID investigationId);

    @NotNull
    CompletableFuture<Integer> getClues(@NotNull UUID investigationId, @NotNull UUID playerId);

    @NotNull
    CompletableFuture<Integer> setPoints(@NotNull UUID investigationId, @NotNull UUID playerId, int points);

    @NotNull
    CompletableFuture<Integer> addPoints(@NotNull UUID investigationId, @NotNull UUID playerId, int amount, @NotNull String reason);

    @NotNull
    CompletableFuture<Boolean> addClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId);

    @NotNull
    CompletableFuture<Integer> addPoints(@NotNull UUID sessionId, int amount, @NotNull String reason);

    /**
     * Counts these clues as brushed out in the detective's open session, creating it when there is
     * none, and pays {@code pointsEach} for each one the session did not count yet. The session and
     * the award of each clue are saved in one write.
     *
     * @param pointsEach the points each newly counted clue pays
     * @param reason     the award reason each clue's points are logged under
     * @return a future resolving to the detective's points in the session afterwards
     */
    @NotNull
    CompletableFuture<Integer> addClues(
            @NotNull UUID investigationId,
            @NotNull UUID playerId,
            @NotNull Set<UUID> clueIds,
            int pointsEach,
            @NotNull String reason);

    /**
     * Takes back clues a detective brushed out of the crime scene: each is forgotten in every session
     * they have on the case, so it is buried again when they search again, and {@code pointsEach}
     * comes off their open session for each one that session had brushed, so had paid for. Nothing
     * is created: a case whose progress was deleted, in memory or in storage, has nothing taken back.
     * Each session changed is written once, and only while its stored row is still there.
     *
     * @param pointsEach the points each clue paid, taken off again
     * @param reason     the award reason the points are logged under
     * @return a future resolving to how many of the clues their open session had brushed, so had paid for
     */
    @NotNull
    CompletableFuture<Integer> takeBackClues(
            @NotNull UUID investigationId,
            @NotNull UUID playerId,
            @NotNull Set<UUID> clueIds,
            int pointsEach,
            @NotNull String reason);

    @NotNull
    CompletableFuture<Boolean> addClue(@NotNull UUID sessionId, @NotNull UUID clueId);

    @NotNull
    CompletableFuture<Void> saveSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Void> restoreSession(@NotNull UUID sessionId);

    /**
     * Rehydrates the persisted, still-active progress sessions of these investigations back into
     * memory, read together rather than one investigation at a time.
     * <p>
     * Sessions live in memory during normal play and are only mirrored to the database, so without this
     * a restart would lose every detective's start time and accumulated clue set. Terminal sessions
     * (completed, canceled or timed out) are deliberately skipped.
     *
     * @param investigationIds the investigations whose sessions should be restored
     * @return a future completing once the sessions have been restored
     */
    @NotNull
    CompletableFuture<Void> restoreSessionsForInvestigations(@NotNull Collection<UUID> investigationIds);

    @NotNull
    CompletableFuture<Void> closeSession(@NotNull UUID sessionId, @NotNull SessionStatus finalStatus);

    @NotNull
    CompletableFuture<Collection<InvestigationProgressSessionDto>> listSessionsByInvestigation(@NotNull UUID investigationId);

    /**
     * Loads all progress sessions for a given player across investigations (in-memory / persisted).
     */
    @NotNull
    CompletableFuture<Collection<InvestigationProgressSessionDto>> loadProgress(@NotNull UUID playerId);

    /**
     * Convenience overload that accepts a Bukkit Player and loads their progress sessions.
     */
    default @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> loadProgress(@NotNull Player player) {
        return loadProgress(player.getUniqueId());
    }

    /**
     * Records that a detective analyzed a clue with the investigation scanner, and pays
     * {@code points} for it when it is the first scan of that clue in the session. The session and
     * the award are saved in one write; a scan that pays nothing writes no award.
     * <p>
     * Scanning is tracked apart from {@link #addClue(UUID, UUID, UUID)} (brushing a clue out of the
     * crime scene): they are different acts, so brushing a clue never marks it scanned and vice
     * versa. Scans do not count toward the session's clues-found total.
     *
     * @param points the points the first scan pays, 0 to record the scan alone
     * @param reason the award reason the points are logged under
     * @return a future resolving to the detective's points in the session afterwards, or empty when
     *         the session had scanned that clue already and nothing was paid
     */
    @NotNull CompletableFuture<OptionalInt> addScannedClue(
            @NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId, int points, @NotNull String reason);

    @NotNull CompletableFuture<Boolean> hasScannedClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId);

    @NotNull CompletableFuture<Boolean> hasScannedClue(@NotNull UUID sessionId, @NotNull UUID clueId);

    /**
     * Deletes a single progress session from memory and persistence.
     */
    @NotNull
    CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId);

    /**
     * Deletes all progress sessions associated with the given investigation. This should be
     * called when an investigation is closed/archived to remove transient progress tracking.
     */
    @NotNull
    CompletableFuture<Void> deleteAllProgressForInvestigation(@NotNull UUID investigationId);

    enum SessionStatus {
        CREATED,
        RUNNING,
        PAUSED,
        COMPLETED,
        CANCELLED,
        TIMED_OUT
    }
}



