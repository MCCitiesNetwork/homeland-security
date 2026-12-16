package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager.SessionStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.assertj.core.api.Assertions;


/**
 * Brushing a clue pays once per session - one detective's one claim - and never once per case.
 * Paid once per case, a detective dropped for inactivity who claimed the case again restarted at
 * zero with the clues they had already brushed worth nothing, and case #F08C-57DE went cold on 99
 * of the 100 it needed.
 */
class InvestigationProgressManagerImpTest {

    // The shipped investigation-progress.yml split over #F08C-57DE: four items and a corpse.
    private static final int BRUSH_AWARD = 8;
    private static final int SCAN_AWARD = 15;
    private static final int VISIT_AWARD = 15;
    private static final int SOLVE_THRESHOLD = 100;

    private static final long FIRST_CLAIM_AT = 1_791_623_244_000L;
    private static final long SECOND_CLAIM_AT = 1_791_709_651_000L;

    private final UUID investigation = UUID.fromString("f08c57de-d190-4136-ac73-a83b19271dc6");
    private final UUID detective = UUID.fromString("03637fad-4374-4ac6-8c19-bd52b7fa638a");
    private final UUID corpse = UUID.fromString("d1e7d95a-62b1-472b-8f50-9a658dfee372");
    private final UUID arrow = UUID.fromString("39d83b25-9907-4faf-bb3e-08aa20d5d9af");
    private final List<UUID> items = List.of(
            arrow,
            UUID.fromString("4312bc5d-c3a0-4b71-9c0e-6dd331f932f7"),
            UUID.fromString("a182fda6-49ee-4197-b344-fa2b67d2f936"),
            UUID.fromString("e1ac4d44-51a6-47d3-a004-db934264c60e"));

    private final StoredSessions stored = new StoredSessions();
    private final InvestigationProgressManagerImp manager = new InvestigationProgressManagerImp(
            Logger.getAnonymousLogger(),
            () -> {
                throw new IllegalStateException("InvestigationManager is not initialized yet.");
            });

    InvestigationProgressManagerImpTest() {
        manager.setProgressRepository(stored);
    }

    @Test
    void aSecondClaimCanEarnEnoughToSolveTheCase() {
        UUID firstClaim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        manager.closeSession(firstClaim, SessionStatus.TIMED_OUT).join();

        UUID secondClaim = restore(session(detective, 0, Set.of(), SECOND_CLAIM_AT));
        int progress = manager.addPoints(secondClaim, VISIT_AWARD, "visit_crime_scene").join();
        for (UUID clue : clues()) {
            if (manager.addClue(secondClaim, clue).join()) {
                progress = manager.addPoints(secondClaim, BRUSH_AWARD, "brush_clue").join();
            }
        }
        for (UUID item : items) {
            OptionalInt paid = manager.addScannedClue(investigation, detective, item, SCAN_AWARD, "analyze_evidence").join();
            if (paid.isPresent()) {
                progress = paid.getAsInt();
            }
        }

        Assertions.assertThat(progress).isGreaterThanOrEqualTo(SOLVE_THRESHOLD);
    }

    @Test
    void aClueBrushedOnTheFirstClaimPaysAgainOnTheSecond() {
        UUID firstClaim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        manager.closeSession(firstClaim, SessionStatus.TIMED_OUT).join();

        UUID secondClaim = restore(session(detective, 0, Set.of(), SECOND_CLAIM_AT));

        Assertions.assertThat(manager.addClue(secondClaim, corpse).join()).isTrue();
        Assertions.assertThat(manager.addClue(secondClaim, arrow).join()).isTrue();
    }

    @Test
    void aClueBrushedTwiceInOneClaimPaysOnce() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));

        Assertions.assertThat(manager.addClue(claim, arrow).join()).isTrue();
        Assertions.assertThat(manager.addClue(claim, arrow).join()).isFalse();
    }

    @Test
    void aClueBrushedBeforeARestartStillPaysNothingAfterIt() {
        UUID claim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));

        Assertions.assertThat(manager.addClue(claim, arrow).join()).isFalse();
    }

    @Test
    void aClueOneDetectiveBrushedStillPaysTheOther() {
        UUID partner = UUID.fromString("7a2c91e4-5b3d-4f60-8e17-c4d9b02f6a35");
        restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        UUID partnerClaim = restore(session(partner, 0, Set.of(), SECOND_CLAIM_AT));

        Assertions.assertThat(manager.addClue(partnerClaim, arrow).join()).isTrue();
    }

    @Test
    void aClueTakenBackIsNoLongerBrushedAndPaysOnceMoreWhenBrushedAgain() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        Assertions.assertThat(manager.addClue(claim, arrow).join()).isTrue();
        manager.addPoints(claim, BRUSH_AWARD, "brush_clue").join();

        Assertions.assertThat(manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join()).isEqualTo(1);
        InvestigationProgressSessionDto after = manager.getSession(claim).join().orElseThrow();
        Assertions.assertThat(after.processedClueIds()).doesNotContain(arrow);
        Assertions.assertThat(after.cluesFound()).isZero();
        Assertions.assertThat(after.points()).isZero();
        Assertions.assertThat(manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join()).isZero();
        Assertions.assertThat(manager.addClue(claim, arrow).join()).isTrue();
    }

    @Test
    void aClueTakenBackIsWrittenOnlyWhereItsSessionIsStillStored() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        manager.addClue(claim, arrow).join();

        manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join();

        Assertions.assertThat(stored.writtenIfStored).last()
                .isEqualTo(new WrittenIfStored(claim, List.of(-BRUSH_AWARD), "clue_taken_back"));
        Assertions.assertThat(stored.plainSaves).isEmpty();
    }

    @Test
    void cluesTakenBackTogetherAreWrittenOnceWithAnAwardRowEach() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        manager.addClues(investigation, detective, Set.copyOf(items), BRUSH_AWARD, "brush_clue").join();
        stored.writtenIfStored.clear();

        Assertions.assertThat(manager.takeBackClues(investigation, detective, Set.of(arrow, items.get(1), corpse),
                BRUSH_AWARD, "clue_taken_back").join()).isEqualTo(2);

        Assertions.assertThat(stored.writtenIfStored)
                .containsExactly(new WrittenIfStored(claim, List.of(-BRUSH_AWARD, -BRUSH_AWARD), "clue_taken_back"));
        Assertions.assertThat(manager.getSession(claim).join().orElseThrow().points()).isEqualTo(2 * BRUSH_AWARD);
    }

    @Test
    void cluesCountedTogetherPayOnlyTheNewOnesInOneWrite() {
        UUID claim = restore(session(detective, 31, Set.of(corpse), FIRST_CLAIM_AT));

        int progress = manager.addClues(investigation, detective, Set.of(corpse, arrow, items.get(1)), BRUSH_AWARD, "brush_clue").join();

        Assertions.assertThat(progress).isEqualTo(31 + 2 * BRUSH_AWARD);
        Assertions.assertThat(stored.writtenIfStored)
                .containsExactly(new WrittenIfStored(claim, List.of(BRUSH_AWARD, BRUSH_AWARD), "brush_clue"));
        Assertions.assertThat(manager.getSession(claim).join().orElseThrow().cluesFound()).isEqualTo(3);
    }

    @Test
    void pointsAndTheirAwardRowAreWrittenTogetherToAStoredSession() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));

        manager.addPoints(claim, VISIT_AWARD, "visit_crime_scene").join();
        manager.addPoints(investigation, detective, SOLVE_THRESHOLD, "solved").join();

        Assertions.assertThat(stored.writtenIfStored).containsExactly(
                new WrittenIfStored(claim, List.of(VISIT_AWARD), "visit_crime_scene"),
                new WrittenIfStored(claim, List.of(SOLVE_THRESHOLD), "solved"));
        Assertions.assertThat(stored.plainSaves).isEmpty();
    }

    @Test
    void cluesThatPayNothingWriteNoAwardRows() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));

        manager.addClues(investigation, detective, Set.of(arrow, corpse), 0, "brush_clue").join();
        manager.takeBackClues(investigation, detective, Set.of(arrow), 0, "clue_taken_back").join();

        Assertions.assertThat(stored.writtenIfStored).containsExactly(
                new WrittenIfStored(claim, List.of(), "brush_clue"),
                new WrittenIfStored(claim, List.of(), "clue_taken_back"));
    }

    @Test
    void aScanIsCountedAndPaidInOneWriteAndOnlyOnce() {
        UUID claim = restore(session(detective, 31, Set.of(), FIRST_CLAIM_AT));

        Assertions.assertThat(manager.addScannedClue(investigation, detective, arrow, SCAN_AWARD, "analyze_evidence").join())
                .hasValue(31 + SCAN_AWARD);
        Assertions.assertThat(manager.addScannedClue(investigation, detective, arrow, SCAN_AWARD, "analyze_evidence").join())
                .isEmpty();

        Assertions.assertThat(stored.writtenIfStored)
                .containsExactly(new WrittenIfStored(claim, List.of(SCAN_AWARD), "analyze_evidence"));
        Assertions.assertThat(manager.getSession(claim).join().orElseThrow().scannedClueIds()).containsExactly(arrow);
    }

    @Test
    void closingOrSavingASessionWritesItOnlyWhileItIsStored() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        stored.rows.remove(claim);

        manager.saveSession(claim).join();
        manager.closeSession(claim, SessionStatus.TIMED_OUT).join();

        Assertions.assertThat(stored.refused).containsExactly(claim, claim);
        Assertions.assertThat(stored.plainSaves).isEmpty();
    }

    @Test
    void aSaveQueuedBehindASlowOneDoesNotBringBackAWipedCase() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        CompletableFuture<Boolean> slow = new CompletableFuture<>();
        stored.nextWrite = slow;
        manager.addClue(claim, arrow).join();
        // Asked of the writer only once the slow save is done.
        manager.addScannedClue(investigation, detective, arrow, 0, "analyze_evidence").join();
        Assertions.assertThat(stored.writtenIfStored).hasSize(1);

        manager.deleteAllProgressForInvestigation(investigation).join();
        // The delete leaves the queue as it is: its saves are still running, and leave as they end.
        Assertions.assertThat(manager.hasQueuedSave(claim)).isTrue();
        slow.complete(true);
        Assertions.assertThat(manager.hasQueuedSave(claim)).isFalse();

        // The queued save reached the writer after the delete, and found no row to write.
        Assertions.assertThat(stored.refused).containsExactly(claim);
        Assertions.assertThat(stored.plainSaves).isEmpty();
        Assertions.assertThat(stored.rows).isEmpty();
    }

    @Test
    void shutdownWaitsForATakeBackQueuedBehindASlowSave() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        CompletableFuture<Boolean> slow = new CompletableFuture<>();
        CompletableFuture<Boolean> takeBack = new CompletableFuture<>();
        stored.nextWrite = slow;
        manager.addClue(claim, arrow).join();
        // A search cancelled at shutdown: its take-back waits behind the save still running.
        manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join();

        CompletableFuture<Void> flushed = manager.queuedSaves();
        Assertions.assertThat(flushed).isNotDone();

        stored.nextWrite = takeBack;
        slow.complete(true);
        // The take-back is now asked of the writer, and shutdown still waits for it.
        Assertions.assertThat(stored.writtenIfStored).last()
                .isEqualTo(new WrittenIfStored(claim, List.of(-BRUSH_AWARD), "clue_taken_back"));
        Assertions.assertThat(flushed).isNotDone();

        takeBack.complete(true);
        Assertions.assertThat(flushed).isDone();
    }

    @Test
    void aClosedSessionLeavesNoSaveQueued() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));

        manager.closeSession(claim, SessionStatus.TIMED_OUT).join();

        Assertions.assertThat(manager.hasQueuedSave(claim)).isFalse();
    }

    @Test
    void aSaveQueuedWhileTheEarlierOneRunsKeepsItsPlaceAndItsOrder() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        CompletableFuture<Boolean> firstWrite = new CompletableFuture<>();
        CompletableFuture<Boolean> secondWrite = new CompletableFuture<>();
        stored.nextWrite = firstWrite;
        manager.addClue(claim, items.get(0)).join();
        manager.addClue(claim, items.get(1)).join();
        Assertions.assertThat(stored.writtenIfStored).hasSize(1);

        stored.nextWrite = secondWrite;
        firstWrite.complete(true);

        // The first save is done and the second now runs: the session's queue still holds it.
        Assertions.assertThat(stored.writtenIfStored).hasSize(2);
        Assertions.assertThat(manager.hasQueuedSave(claim)).isTrue();

        CompletableFuture<Void> closed = manager.closeSession(claim, SessionStatus.TIMED_OUT);
        Assertions.assertThat(stored.writtenIfStored).hasSize(2);
        Assertions.assertThat(closed).isNotDone();

        secondWrite.complete(true);
        closed.join();

        Assertions.assertThat(stored.writtenIfStored).hasSize(3);
        Assertions.assertThat(manager.hasQueuedSave(claim)).isFalse();
    }

    @Test
    void aClueTakenBackAfterTheCaseWentColdCreatesNothing() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));
        manager.addClue(claim, arrow).join();
        manager.deleteAllProgressForInvestigation(investigation).join();
        stored.writtenIfStored.clear();

        Assertions.assertThat(manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join()).isZero();
        Assertions.assertThat(manager.getSession(claim).join()).isEmpty();
        Assertions.assertThat(manager.getActiveSession(investigation, detective).join()).isEmpty();
        Assertions.assertThat(stored.writtenIfStored).isEmpty();
    }

    @Test
    void aClueTakenBackLeavesAnEarlierClaimToo() {
        UUID firstClaim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        manager.closeSession(firstClaim, SessionStatus.CANCELLED).join();
        UUID secondClaim = restore(session(detective, 0, Set.of(), SECOND_CLAIM_AT));

        // The open claim never paid for it, so nothing is to be taken off; the search still buries it.
        Assertions.assertThat(manager.takeBackClues(investigation, detective, Set.of(arrow), BRUSH_AWARD, "clue_taken_back").join()).isZero();
        Assertions.assertThat(manager.getSession(firstClaim).join().orElseThrow().processedClueIds()).containsExactly(corpse);
        Assertions.assertThat(manager.getSession(firstClaim).join().orElseThrow().points()).isEqualTo(31);
        Assertions.assertThat(manager.getSession(secondClaim).join().orElseThrow().processedClueIds()).isEmpty();
    }

    private @NotNull List<UUID> clues() {
        List<UUID> clues = new ArrayList<>(items);
        clues.add(corpse);
        return clues;
    }

    /** Loads one running session the way a boot does, through the repository. */
    private @NotNull UUID restore(@NotNull InvestigationProgressSessionDto session) {
        stored.sessions = List.of(session);
        stored.rows.add(session.sessionId());
        manager.restoreSessionsForInvestigations(List.of(investigation)).join();
        return session.sessionId();
    }

    private @NotNull InvestigationProgressSessionDto session(
            @NotNull UUID player, int points, @NotNull Set<UUID> brushed, long startedAt) {
        return new InvestigationProgressSessionDto(
                UUID.randomUUID(), investigation, player, points, brushed.size(),
                brushed, Set.of(), SessionStatus.RUNNING.name(), startedAt, startedAt + 61_000L, OptionalLong.empty());
    }

    /**
     * Serves whichever sessions the test last put in it, knows which rows are stored, and keeps
     * every save it is asked for; everything else is the no-op.
     */
    private static final class StoredSessions extends InvestigationProgressRepositoryNoop {

        private List<InvestigationProgressSessionDto> sessions = List.of();
        private final List<WrittenIfStored> writtenIfStored = new ArrayList<>();
        private final List<UUID> plainSaves = new ArrayList<>();
        private final List<UUID> refused = new ArrayList<>();
        private final Set<UUID> rows = new HashSet<>();
        /** What the next stored-only write answers, once; then they answer at once. */
        private @Nullable CompletableFuture<Boolean> nextWrite;

        @Override
        public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigations(@NotNull Collection<UUID> investigationIds) {
            return CompletableFuture.completedFuture(sessions);
        }

        @Override
        public @NotNull CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session) {
            plainSaves.add(session.sessionId());
            rows.add(session.sessionId());
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Boolean> saveSessionIfStored(
                @NotNull InvestigationProgressSessionDto session, @NotNull List<Integer> awards, @NotNull String reason) {
            if (!rows.contains(session.sessionId())) {
                refused.add(session.sessionId());
                return CompletableFuture.completedFuture(false);
            }
            writtenIfStored.add(new WrittenIfStored(session.sessionId(), awards, reason));
            CompletableFuture<Boolean> answer = nextWrite == null ? CompletableFuture.completedFuture(true) : nextWrite;
            nextWrite = null;
            return answer;
        }

        @Override
        public @NotNull CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId) {
            rows.clear();
            return CompletableFuture.completedFuture(null);
        }
    }

    private record WrittenIfStored(@NotNull UUID sessionId, @NotNull List<Integer> awards, @NotNull String reason) {
    }
}
