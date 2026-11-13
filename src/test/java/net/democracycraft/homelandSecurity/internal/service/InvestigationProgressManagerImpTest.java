package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager.SessionStatus;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.data.repository.InvestigationProgressRepositoryNoop;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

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
    private final InvestigationProgressManagerImp manager = new InvestigationProgressManagerImp();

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
            if (manager.addScannedClue(investigation, detective, item).join()) {
                progress = manager.addPoints(secondClaim, SCAN_AWARD, "analyze_evidence").join();
            }
        }

        assertThat(progress).isGreaterThanOrEqualTo(SOLVE_THRESHOLD);
    }

    @Test
    void aClueBrushedOnTheFirstClaimPaysAgainOnTheSecond() {
        UUID firstClaim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        manager.closeSession(firstClaim, SessionStatus.TIMED_OUT).join();

        UUID secondClaim = restore(session(detective, 0, Set.of(), SECOND_CLAIM_AT));

        assertThat(manager.addClue(secondClaim, corpse).join()).isTrue();
        assertThat(manager.addClue(secondClaim, arrow).join()).isTrue();
    }

    @Test
    void aClueBrushedTwiceInOneClaimPaysOnce() {
        UUID claim = restore(session(detective, 0, Set.of(), FIRST_CLAIM_AT));

        assertThat(manager.addClue(claim, arrow).join()).isTrue();
        assertThat(manager.addClue(claim, arrow).join()).isFalse();
    }

    @Test
    void aClueBrushedBeforeARestartStillPaysNothingAfterIt() {
        UUID claim = restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));

        assertThat(manager.addClue(claim, arrow).join()).isFalse();
    }

    @Test
    void aClueOneDetectiveBrushedStillPaysTheOther() {
        UUID partner = UUID.fromString("7a2c91e4-5b3d-4f60-8e17-c4d9b02f6a35");
        restore(session(detective, 31, Set.of(corpse, arrow), FIRST_CLAIM_AT));
        UUID partnerClaim = restore(session(partner, 0, Set.of(), SECOND_CLAIM_AT));

        assertThat(manager.addClue(partnerClaim, arrow).join()).isTrue();
    }

    private @NotNull List<UUID> clues() {
        List<UUID> clues = new ArrayList<>(items);
        clues.add(corpse);
        return clues;
    }

    /** Loads one running session the way a boot does, through the repository. */
    private @NotNull UUID restore(@NotNull InvestigationProgressSessionDto session) {
        stored.sessions = List.of(session);
        manager.restoreSessionsForInvestigations(List.of(investigation)).join();
        return session.sessionId();
    }

    private @NotNull InvestigationProgressSessionDto session(
            @NotNull UUID player, int points, @NotNull Set<UUID> brushed, long startedAt) {
        return new InvestigationProgressSessionDto(
                UUID.randomUUID(), investigation, player, points, brushed.size(),
                brushed, Set.of(), SessionStatus.RUNNING.name(), startedAt, startedAt + 61_000L, null);
    }

    /** Serves whichever sessions the test last put in it; everything else is the no-op. */
    private static final class StoredSessions extends InvestigationProgressRepositoryNoop {

        private List<InvestigationProgressSessionDto> sessions = List.of();

        @Override
        public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigations(@NotNull Collection<UUID> investigationIds) {
            return CompletableFuture.completedFuture(sessions);
        }
    }
}
