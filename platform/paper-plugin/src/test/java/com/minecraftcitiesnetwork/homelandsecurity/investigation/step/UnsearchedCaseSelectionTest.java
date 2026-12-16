package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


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
    private static final UUID FINISHED_CASE = Players.named("case-finished");
    private static final UUID SECOND_CASE = Players.named("case-second");
    private static final UUID THIRD_CASE = Players.named("case-third");
    private static final UUID SOMEBODY_ELSES_CASE = Players.named("case-somebody-elses");

    @Test
    @DisplayName("another open case takes over from the one just searched")
    void anotherOpenCaseTakesOver() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, Players.ALICE);
        Investigation<?, ?> stillOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, Players.ALICE);

        Assertions.assertThat(nextFor(List.of(searched, stillOpen), Players.ALICE, FINISHED_CASE))
                .as("the scene ALICE has not searched yet is where her steps belong")
                .contains(stillOpen);
    }

    @Test
    @DisplayName("with every case searched, nothing takes over and the steps go to the scanner")
    void everyCaseSearchedPicksNothing() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, Players.ALICE);
        Investigation<?, ?> alsoSearched = caseOf(SECOND_CASE, InvestigationStatus.SEARCHED, Players.ALICE);

        Assertions.assertThat(nextFor(List.of(searched, alsoSearched), Players.ALICE, FINISHED_CASE))
                .as("nothing is left to search, so the step sequence carries on as it does today")
                .isEmpty();
    }

    @Test
    @DisplayName("the case the steps already follow keeps them while it is unsearched")
    void theFollowedCaseKeepsTheSteps() {
        // ALICE searched SECOND_CASE, but her steps follow FINISHED_CASE, which is still open. The
        // pre-existing rule is that whichever case was chosen last owns the steps; a search finishing
        // on some other case must not quietly move her off it, however many others are open.
        Investigation<?, ?> followedAndOpen = caseOf(FINISHED_CASE, InvestigationStatus.OPEN, Players.ALICE);
        Investigation<?, ?> alsoOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, Players.ALICE);
        Investigation<?, ?> alsoOpenToo = caseOf(THIRD_CASE, InvestigationStatus.OPEN, Players.ALICE);

        Assertions.assertThat(nextFor(List.of(alsoOpen, alsoOpenToo, followedAndOpen), Players.ALICE, FINISHED_CASE))
                .as("the case she is following is unsearched, so it stays hers")
                .contains(followedAndOpen);
    }

    @Test
    @DisplayName("with several unsearched cases, the first one listed wins")
    void severalUnsearchedCasesTakeTheFirstListed() {
        // The tie-break is not invented here: it is the one the action bar's own fallback scan uses,
        // the first live case the investigation manager lists for this detective.
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, Players.ALICE);
        Investigation<?, ?> firstListed = caseOf(SECOND_CASE, InvestigationStatus.OPEN, Players.ALICE);
        Investigation<?, ?> secondListed = caseOf(THIRD_CASE, InvestigationStatus.OPEN, Players.ALICE);

        Assertions.assertThat(nextFor(List.of(searched, firstListed, secondListed), Players.ALICE, FINISHED_CASE))
                .contains(firstListed);
        Assertions.assertThat(nextFor(List.of(searched, secondListed, firstListed), Players.ALICE, FINISHED_CASE))
                .as("listing order decides it, and nothing else does")
                .contains(secondListed);
    }

    @Test
    @DisplayName("a case somebody else is the detective on is never picked up")
    void somebodyElsesCaseIsNeverPickedUp() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, Players.ALICE);
        Investigation<?, ?> bobsOpenCase = caseOf(SOMEBODY_ELSES_CASE, InvestigationStatus.OPEN, Players.BOB);

        Assertions.assertThat(nextFor(List.of(searched, bobsOpenCase), Players.ALICE, FINISHED_CASE))
                .as("an open scene ALICE was never assigned is not her search to run")
                .isEmpty();
    }

    @Test
    @DisplayName("a case that is not claimed or is already over is never picked up")
    void onlyClaimedAndUnfinishedCasesCount() {
        Investigation<?, ?> searched = caseOf(FINISHED_CASE, InvestigationStatus.SEARCHED, Players.ALICE);
        Investigation<?, ?> reported = caseOf(SECOND_CASE, InvestigationStatus.REPORTED, Players.ALICE);
        Investigation<?, ?> solved = caseOf(THIRD_CASE, InvestigationStatus.SOLVED, Players.ALICE);
        Investigation<?, ?> cold = caseOf(Players.named("case-cold"), InvestigationStatus.COLD, Players.ALICE);
        Investigation<?, ?> notReported = caseOf(Players.named("case-unreported"), InvestigationStatus.NOT_REPORTED, Players.ALICE);

        Assertions.assertThat(nextFor(List.of(searched, reported, solved, cold, notReported), Players.ALICE, FINISHED_CASE))
                .as("only OPEN means a claimed scene whose search has not happened yet")
                .isEmpty();
    }

    @Test
    @DisplayName("following nothing at all still finds the unsearched case")
    void followingNothingStillFindsTheUnsearchedCase() {
        Investigation<?, ?> stillOpen = caseOf(SECOND_CASE, InvestigationStatus.OPEN, Players.ALICE);

        Assertions.assertThat(UnsearchedCaseSelection.nextCaseToSearch(List.of(stillOpen), Players.ALICE))
                .contains(stillOpen);
    }

    @Test
    void noCasesAtAllPicksNothing() {
        Assertions.assertThat(nextFor(List.of(), Players.ALICE, FINISHED_CASE)).isEmpty();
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
        MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(caseId);
        Mockito.when(investigation.status()).thenReturn(status);
        Mockito.when(investigation.isDetective(detectiveId)).thenReturn(true);
        return investigation;
    }
}
