package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Where a detective is sent once they finish searching a scene.
 * <p>
 * A detective can hold more than one case, and the step sequence only ever walks the one case the
 * action bar follows: finishing a search sent them straight to the evidence scanner while a second
 * crime scene stood unsearched, waiting to go cold on its own clock. The two things this rule has to
 * get right are which case is picked up and, just as importantly, which is left alone - moving
 * somebody off a case they chose would be the same defect from the other side.
 */
class UnsearchedCaseSelectionTest {

    /** The case the detective was working when the search finished. */
    private static final UUID FINISHED_CASE = named("case-finished");
    private static final UUID SECOND_CASE = named("case-second");
    private static final UUID THIRD_CASE = named("case-third");
    private static final UUID SOMEBODY_ELSES_CASE = named("case-somebody-elses");

    @Test
    @DisplayName("another open case takes over from the one just searched")
    void anotherOpenCaseTakesOver() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, ALICE);
        Investigation<?, ?> stillOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, ALICE);

        assertThat(nextFor(List.of(searched, stillOpen), ALICE, FINISHED_CASE))
                .as("the scene ALICE has not searched yet is where her steps belong")
                .contains(stillOpen);
    }

    @Test
    @DisplayName("with every case searched, nothing takes over and the steps go to the scanner")
    void everyCaseSearchedPicksNothing() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, ALICE);
        Investigation<?, ?> alsoSearched = caseOf(SECOND_CASE, InvestigationStatus.SEARCHED, ALICE);

        assertThat(nextFor(List.of(searched, alsoSearched), ALICE, FINISHED_CASE))
                .as("nothing is left to search, so the step sequence carries on as it does today")
                .isEmpty();
    }

    @Test
    @DisplayName("the case the steps already follow keeps them while it is unsearched")
    void theFollowedCaseKeepsTheSteps() {
        // ALICE searched SECOND_CASE, but her steps follow FINISHED_CASE, which is still open. The
        // pre-existing rule is that whichever case was chosen last owns the steps; a search finishing
        // on some other case must not quietly move her off it, however many others are open.
        Investigation<?, ?> followedAndOpen = caseOf(FINISHED_CASE, InvestigationStatus.OPEN, ALICE);
        Investigation<?, ?> alsoOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, ALICE);
        Investigation<?, ?> alsoOpenToo = caseOf(THIRD_CASE, InvestigationStatus.OPEN, ALICE);

        assertThat(nextFor(List.of(alsoOpen, alsoOpenToo, followedAndOpen), ALICE, FINISHED_CASE))
                .as("the case she is following is unsearched, so it stays hers")
                .contains(followedAndOpen);
    }

    @Test
    @DisplayName("with several unsearched cases, the first one listed wins")
    void severalUnsearchedCasesTakeTheFirstListed() {
        // The tie-break is not invented here: it is the one the action bar's own fallback scan uses,
        // the first live case the investigation manager lists for this detective.
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, ALICE);
        Investigation<?, ?> firstListed = caseOf(SECOND_CASE, InvestigationStatus.OPEN, ALICE);
        Investigation<?, ?> secondListed = caseOf(THIRD_CASE, InvestigationStatus.OPEN, ALICE);

        assertThat(nextFor(List.of(searched, firstListed, secondListed), ALICE, FINISHED_CASE))
                .contains(firstListed);
        assertThat(nextFor(List.of(searched, secondListed, firstListed), ALICE, FINISHED_CASE))
                .as("listing order decides it, and nothing else does")
                .contains(secondListed);
    }

    @Test
    @DisplayName("a case somebody else is the detective on is never picked up")
    void somebodyElsesCaseIsNeverPickedUp() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, ALICE);
        Investigation<?, ?> bobsOpenCase = caseOf(SOMEBODY_ELSES_CASE, InvestigationStatus.OPEN, BOB);

        assertThat(nextFor(List.of(searched, bobsOpenCase), ALICE, FINISHED_CASE))
                .as("an open scene ALICE was never assigned is not her search to run")
                .isEmpty();
    }

    @Test
    @DisplayName("a case that is not claimed or is already over is never picked up")
    void onlyClaimedAndUnfinishedCasesCount() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, ALICE);
        Investigation<?, ?> reported = caseOf(SECOND_CASE, InvestigationStatus.REPORTED, ALICE);
        Investigation<?, ?> solved = caseOf(THIRD_CASE, InvestigationStatus.SOLVED, ALICE);
        Investigation<?, ?> cold = caseOf(named("case-cold"), InvestigationStatus.COLD, ALICE);
        Investigation<?, ?> notReported = caseOf(named("case-unreported"), InvestigationStatus.NOT_REPORTED, ALICE);

        assertThat(nextFor(List.of(searched, reported, solved, cold, notReported), ALICE, FINISHED_CASE))
                .as("only OPEN means a claimed scene whose search has not happened yet")
                .isEmpty();
    }

    @Test
    @DisplayName("following nothing at all still finds the unsearched case")
    void followingNothingStillFindsTheUnsearchedCase() {
        Investigation<?, ?> stillOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, ALICE);

        assertThat(nextFor(List.of(stillOpen), ALICE, null))
                .contains(stillOpen);
    }

    @Test
    void noCasesAtAllPicksNothing() {
        assertThat(nextFor(List.of(), ALICE, FINISHED_CASE)).isEmpty();
    }

    private static Optional<Investigation<?, ?>> nextFor(
            List<Investigation<?, ?>> cases,
            UUID detectiveId,
            UUID followedId
    ) {
        return UnsearchedCaseSelection.nextCaseToSearch(cases, detectiveId, followedId);
    }

    /**
     * One case, with its own identifier, its own status and its own single detective.
     * <p>
     * A mock rather than a {@code MurderInvestigationImp}: building the real one needs a corpse, a
     * victim and a fight, none of which this rule reads. The three accessors it does read are flat -
     * an id, an enum and a membership test - so there is no nested shape a double can get wrong
     * here, unlike the attack types the attribution fixtures have to be built out of production.
     */
    private static Investigation<?, ?> caseOf(UUID caseId, InvestigationStatus status, UUID detectiveId) {
        MurderInvestigation investigation = mock(MurderInvestigation.class);
        when(investigation.getUniqueIdentifier()).thenReturn(caseId);
        when(investigation.getStatus()).thenReturn(status);
        when(investigation.isDetective(detectiveId)).thenReturn(true);
        return investigation;
    }
}
