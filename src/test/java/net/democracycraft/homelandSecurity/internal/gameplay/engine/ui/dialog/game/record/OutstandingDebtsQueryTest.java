package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import org.junit.jupiter.api.Test;

/**
 * The sorts and the government filter of the Outstanding debts list, over four debts with distinct
 * amounts, levy times and governments.
 */
class OutstandingDebtsQueryTest {

    private static final long DAY_MS = 86_400_000L;
    private static final long BASE_MS = 1_700_000_000_000L;

    private static final String CAPITAL = "capital-government";
    private static final String HARBOUR = "harbour-government";

    /** Owes 300 of 500, levied on day 2, owed to the capital. */
    private static final FineDebt ALDER = debt("Alder", CAPITAL, 50_000L, 20_000L, BASE_MS + 2 * DAY_MS, null);
    /** Owes 900, levied on day 4, owed to the harbour, a payment in progress. */
    private static final FineDebt BIRCH = debt("Birch", HARBOUR, 90_000L, 0L, BASE_MS + 4 * DAY_MS, 12_300L);
    /** Owes 70, levied on day 1, owed to the capital. */
    private static final FineDebt CEDAR = debt("Cedar", CAPITAL, 7_000L, 0L, BASE_MS + DAY_MS, null);
    /** Owes 1,200, levied on day 3, owed to the harbour. */
    private static final FineDebt DOGWOOD = debt("Dogwood", HARBOUR, 150_000L, 30_000L, BASE_MS + 3 * DAY_MS, null);

    private static final List<FineDebt> DEBTS = List.of(ALDER, BIRCH, CEDAR, DOGWOOD);

    private static final Map<UUID, String> NAMES = Map.of(
            ALDER.debtor(), "Alder", BIRCH.debtor(), "Birch", CEDAR.debtor(), "Cedar", DOGWOOD.debtor(), "Dogwood");

    private static FineDebt debt(String name, String government, long amountCents, long paidCents,
                                 long leviedAtEpochMs, Long pendingCents) {
        return new FineDebt(UUID.nameUUIDFromBytes(("debt-" + name).getBytes()),
                UUID.nameUUIDFromBytes(("debtor-" + name).getBytes()), government,
                UUID.nameUUIDFromBytes(("jailing-" + name).getBytes()), "reason " + name,
                amountCents, paidCents, 0L, leviedAtEpochMs, null, 1, pendingCents);
    }

    private static List<String> names(ListPage<FineDebt> page) {
        return page.items().stream().map(debt -> NAMES.get(debt.debtor())).toList();
    }

    private static ListPage<FineDebt> run(String find, String government, OutstandingDebtsQuery.Sort sort) {
        return OutstandingDebtsQuery.of(find, government, sort, 1)
                .apply(DEBTS, debt -> NAMES.get(debt.debtor()), 10);
    }

    @Test
    void largestPutsTheMostStillOwedFirst() {
        assertThat(names(run("", null, OutstandingDebtsQuery.Sort.LARGEST)))
                .containsExactly("Dogwood", "Birch", "Alder", "Cedar");
    }

    @Test
    void oldestPutsTheEarliestLevyFirst() {
        assertThat(names(run("", null, OutstandingDebtsQuery.Sort.OLDEST)))
                .containsExactly("Cedar", "Alder", "Dogwood", "Birch");
    }

    @Test
    void inProgressPutsAPendingPaymentFirstThenTheOldest() {
        assertThat(names(run("", null, OutstandingDebtsQuery.Sort.IN_PROGRESS)))
                .containsExactly("Birch", "Cedar", "Alder", "Dogwood");
    }

    @Test
    void theGovernmentFilterKeepsOnlyThatGovernmentsDebts() {
        ListPage<FineDebt> page = run("", CAPITAL, OutstandingDebtsQuery.Sort.LARGEST);

        assertThat(names(page)).containsExactly("Alder", "Cedar");
        assertThat(page.matches()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(4);
    }

    @Test
    void noGovernmentKeepsEveryDebt() {
        assertThat(run("", null, OutstandingDebtsQuery.Sort.OLDEST).matches()).isEqualTo(4);
    }

    @Test
    void findAndTheFilterBothApply() {
        assertThat(names(run("o", HARBOUR, OutstandingDebtsQuery.Sort.OLDEST))).containsExactly("Dogwood");
    }

    @Test
    void aSortIsReadBackFromItsId() {
        for (OutstandingDebtsQuery.Sort sort : OutstandingDebtsQuery.Sort.values()) {
            assertThat(OutstandingDebtsQuery.Sort.fromId(sort.id())).contains(sort);
        }
        assertThat(OutstandingDebtsQuery.Sort.fromId("biggest")).isEmpty();
    }

    @Test
    void anOverviewListsEveryGovernmentAndWhatEachOwesAllTold() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "", id -> NAMES.get(id));

        assertThat(overview.governments()).containsExactly(CAPITAL, HARBOUR);
        assertThat(overview.owed(CAPITAL)).isEqualTo(30_000L + 7_000L);
        assertThat(overview.owed(HARBOUR)).isEqualTo(90_000L + 120_000L);
        assertThat(overview.owed(null)).isEqualTo(247_000L);
    }

    @Test
    void anOverviewAddsUpOnlyTheDebtsTheFindMatchesButStillNamesEveryGovernment() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "ced", id -> NAMES.get(id));

        assertThat(overview.governments()).containsExactly(CAPITAL, HARBOUR);
        assertThat(overview.owed(null)).isEqualTo(7_000L);
        assertThat(overview.owed(HARBOUR)).isZero();
    }

    @Test
    void anOverviewsTotalAgreesWithWhatTheQueryMatches() {
        for (String find : List.of("", "o", "ced", "zzz")) {
            for (String government : Arrays.asList(null, CAPITAL, HARBOUR)) {
                long fromQuery = OutstandingDebtsQuery.of(find, government, OutstandingDebtsQuery.Sort.OLDEST, 1)
                        .apply(DEBTS, debt -> NAMES.get(debt.debtor()), 10).items().stream()
                        .mapToLong(FineDebt::remainingCents).sum();

                assertThat(OutstandingDebtsQuery.overview(DEBTS, find, id -> NAMES.get(id)).owed(government))
                        .as("find '%s' in %s", find, government).isEqualTo(fromQuery);
            }
        }
    }

    @Test
    void aGovernmentWithNoDebtsLeftIsNotKept() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "", id -> NAMES.get(id));

        assertThat(overview.kept(CAPITAL)).contains(CAPITAL);
        assertThat(overview.kept("gone-government")).isEmpty();
        assertThat(overview.kept(null)).isEmpty();
    }
}
