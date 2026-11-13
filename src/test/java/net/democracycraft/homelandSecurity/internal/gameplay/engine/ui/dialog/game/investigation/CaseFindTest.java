package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * How the case board's find box matches a case: by reference, and by a player in any part of it.
 */
class CaseFindTest {

    private static final UUID ALDER = UUID.fromString("0a1d0000-0000-4000-8000-000000000001");
    private static final UUID BIRCH = UUID.fromString("0b1c0000-0000-4000-8000-000000000002");
    private static final UUID CEDAR = UUID.fromString("0cede000-0000-4000-8000-000000000003");
    private static final UUID DOGWOOD = UUID.fromString("0d09000d-0000-4000-8000-000000000004");

    /** Alder is the victim. */
    private static final CaseFacts FIRST = new CaseFacts(UUID.fromString("a3f9c2b1-1111-4111-8111-111111111111"),
            players(ALDER, BIRCH, CEDAR));
    /** Alder is a suspect. */
    private static final CaseFacts SECOND = new CaseFacts(UUID.fromString("a3f9d4e5-2222-4222-8222-222222222222"),
            players(BIRCH, ALDER, DOGWOOD, CEDAR));
    /** Alder is the detective. */
    private static final CaseFacts THIRD = new CaseFacts(UUID.fromString("7b2e8c40-3333-4333-8333-333333333333"),
            players(DOGWOOD, BIRCH, ALDER));
    /** Alder is in no part of it. */
    private static final CaseFacts FOURTH = new CaseFacts(UUID.fromString("5c6d7e8f-4444-4444-8444-444444444444"),
            players(CEDAR, DOGWOOD, BIRCH));

    private static final List<CaseFacts> CASES = List.of(FIRST, SECOND, THIRD, FOURTH);

    /** The victim, then the suspects, then the detectives, as {@link CaseFacts#of} gathers them. */
    private static Set<UUID> players(UUID... players) {
        return new LinkedHashSet<>(List.of(players));
    }

    private static List<CaseFacts> byReference(String typed) {
        return CaseFind.byReference(CASES, CaseFacts::caseId, typed);
    }

    @Test
    void aFullReferenceWithItsHyphenFindsTheCase() {
        assertThat(byReference("A3F9-C2B1")).containsExactly(FIRST);
    }

    @Test
    void aReferenceWithoutItsHyphenFindsTheCase() {
        assertThat(byReference("A3F9C2B1")).containsExactly(FIRST);
    }

    @Test
    void aReferenceInLowerCaseFindsTheCase() {
        assertThat(byReference("7b2e-8c40")).containsExactly(THIRD);
        assertThat(byReference("7b2e8c40")).containsExactly(THIRD);
    }

    @Test
    void aPrefixSharedByTwoCasesFindsBoth() {
        assertThat(byReference("a3f9")).containsExactlyInAnyOrder(FIRST, SECOND);
    }

    @Test
    void aNameIsNotAReference() {
        assertThat(byReference("Alder")).isEmpty();
        assertThat(byReference("A3F")).isEmpty();
    }

    @Test
    void aKnownPlayersNameIsThePlayerWhetherItStartsOneReferenceOrTwo() {
        CaseFacts cafeOne = new CaseFacts(UUID.fromString("cafe1234-5555-4555-8555-555555555555"), players(ALDER));
        CaseFacts cafeTwo = new CaseFacts(UUID.fromString("cafe9876-6666-4666-8666-666666666666"), players(BIRCH));

        assertThat(CaseFind.byReferenceUnlessPlayer(List.of(cafeOne, FOURTH), CaseFacts::caseId, "Cafe",
                "Cafe"::equals)).isEmpty();
        assertThat(CaseFind.byReferenceUnlessPlayer(List.of(cafeOne, cafeTwo), CaseFacts::caseId, "Cafe",
                "Cafe"::equals)).isEmpty();
    }

    @Test
    void aNameNoPlayerHasIsStillReadAsAReference() {
        CaseFacts cafeOne = new CaseFacts(UUID.fromString("cafe1234-5555-4555-8555-555555555555"), players(ALDER));
        CaseFacts cafeTwo = new CaseFacts(UUID.fromString("cafe9876-6666-4666-8666-666666666666"), players(BIRCH));

        assertThat(CaseFind.byReferenceUnlessPlayer(List.of(cafeOne, FOURTH), CaseFacts::caseId, "Cafe",
                _ -> false)).containsExactly(cafeOne);
        assertThat(CaseFind.byReferenceUnlessPlayer(List.of(cafeOne, cafeTwo), CaseFacts::caseId, "Cafe",
                _ -> false)).containsExactly(cafeOne, cafeTwo);
    }

    @Test
    void aCaseNamingAPlayerInTwoPartsIsListedOnceWithBothInTheOrderFirstMet() {
        List<CaseFind.Entry<CaseFacts>> entries = CaseFind.gather(List.of(SECOND, THIRD), List.of(FIRST),
                List.of(THIRD), CaseFacts::caseId);

        assertThat(entries).extracting(CaseFind.Entry::item).containsExactly(SECOND, THIRD, FIRST);
        assertThat(entries.get(1).roles()).containsExactlyInAnyOrder(CaseRole.SUSPECT, CaseRole.DETECTIVE);
        assertThat(entries.get(2).roles()).containsExactly(CaseRole.VICTIM);
    }

    @Test
    void aListThatIsMissingCountsAsEmpty() {
        assertThat(CaseFind.gather(List.of(SECOND), null, null, CaseFacts::caseId))
                .extracting(CaseFind.Entry::item).containsExactly(SECOND);
    }

    @Test
    void aRoleOptionReadsBackFromItsIdAndAnythingElseMeansEveryRole() {
        for (CaseRole role : CaseRole.values()) {
            assertThat(CaseRole.fromId(role.id())).contains(role);
        }
        assertThat(CaseRole.fromId("all")).isEmpty();
        assertThat(CaseRole.fromId(null)).isEmpty();
    }

    @Test
    void theSearchTextHoldsTheReferenceBothWaysAndEveryoneInTheCase() {
        Map<UUID, String> names = Map.of(ALDER, "Alder", BIRCH, "Birch", CEDAR, "Cedar", DOGWOOD, "Dogwood");

        String text = CaseFind.searchText(SECOND, names::get);

        assertThat(text).contains("A3F9-D4E5", "A3F9D4E5", "Birch", "Alder", "Dogwood", "Cedar");
    }
}
