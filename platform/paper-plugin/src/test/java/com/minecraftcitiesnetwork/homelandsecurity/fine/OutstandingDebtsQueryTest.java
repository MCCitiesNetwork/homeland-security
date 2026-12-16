package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import org.assertj.core.api.Assertions;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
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
    private static final FineDebt ALDER = debt("Alder", CAPITAL, 50_000L, 20_000L, BASE_MS + 2 * DAY_MS, OptionalLong.empty());
    /** Owes 900, levied on day 4, owed to the harbour, a payment in progress. */
    private static final FineDebt BIRCH = debt("Birch", HARBOUR, 90_000L, 0L, BASE_MS + 4 * DAY_MS, OptionalLong.of(12_300L));
    /** Owes 70, levied on day 1, owed to the capital. */
    private static final FineDebt CEDAR = debt("Cedar", CAPITAL, 7_000L, 0L, BASE_MS + DAY_MS, OptionalLong.empty());
    /** Owes 1,200, levied on day 3, owed to the harbour. */
    private static final FineDebt DOGWOOD = debt("Dogwood", HARBOUR, 150_000L, 30_000L, BASE_MS + 3 * DAY_MS, OptionalLong.empty());

    private static final List<FineDebt> DEBTS = List.of(ALDER, BIRCH, CEDAR, DOGWOOD);

    private static final Map<UUID, String> NAMES = Map.of(
            ALDER.debtor(), "Alder", BIRCH.debtor(), "Birch", CEDAR.debtor(), "Cedar", DOGWOOD.debtor(), "Dogwood");

    private static FineDebt debt(String name, String government, long amountCents, long paidCents,
                                 long leviedAtEpochMs, OptionalLong pendingCents) {
        return new FineDebt(UUID.nameUUIDFromBytes(("debt-" + name).getBytes()),
                UUID.nameUUIDFromBytes(("debtor-" + name).getBytes()), government,
                Optional.of(UUID.nameUUIDFromBytes(("jailing-" + name).getBytes())), Optional.of("reason " + name),
                amountCents, paidCents, 0L, leviedAtEpochMs, OptionalLong.empty(), 1, pendingCents);
    }

    private static List<String> names(ListPage<FineDebt> page) {
        return page.items().stream().map(debt -> NAMES.get(debt.debtor())).toList();
    }

    private static ListPage<FineDebt> run(String find, String government, OutstandingDebtsQuery.Sort sort) {
        return query(find, government, sort).apply(DEBTS, debt -> NAMES.get(debt.debtor()), 10);
    }

    private static ListQuery<FineDebt> query(String find, String government, OutstandingDebtsQuery.Sort sort) {
        return government == null
                ? OutstandingDebtsQuery.of(find, sort, 1)
                : OutstandingDebtsQuery.of(find, government, sort, 1);
    }

    @Test
    void largestPutsTheMostStillOwedFirst() {
        Assertions.assertThat(names(run("", null, OutstandingDebtsQuery.Sort.LARGEST)))
                .containsExactly("Dogwood", "Birch", "Alder", "Cedar");
    }

    @Test
    void oldestPutsTheEarliestLevyFirst() {
        Assertions.assertThat(names(run("", null, OutstandingDebtsQuery.Sort.OLDEST)))
                .containsExactly("Cedar", "Alder", "Dogwood", "Birch");
    }

    @Test
    void inProgressPutsAPendingPaymentFirstThenTheOldest() {
        Assertions.assertThat(names(run("", null, OutstandingDebtsQuery.Sort.IN_PROGRESS)))
                .containsExactly("Birch", "Cedar", "Alder", "Dogwood");
    }

    @Test
    void theGovernmentFilterKeepsOnlyThatGovernmentsDebts() {
        ListPage<FineDebt> page = run("", CAPITAL, OutstandingDebtsQuery.Sort.LARGEST);

        Assertions.assertThat(names(page)).containsExactly("Alder", "Cedar");
        Assertions.assertThat(page.matches()).isEqualTo(2);
        Assertions.assertThat(page.total()).isEqualTo(4);
    }

    @Test
    void noGovernmentKeepsEveryDebt() {
        Assertions.assertThat(run("", null, OutstandingDebtsQuery.Sort.OLDEST).matches()).isEqualTo(4);
    }

    @Test
    void findAndTheFilterBothApply() {
        Assertions.assertThat(names(run("o", HARBOUR, OutstandingDebtsQuery.Sort.OLDEST))).containsExactly("Dogwood");
    }

    @Test
    void aSortIsReadBackFromItsId() {
        for (OutstandingDebtsQuery.Sort sort : OutstandingDebtsQuery.Sort.values()) {
            Assertions.assertThat(OutstandingDebtsQuery.Sort.fromId(sort.id())).contains(sort);
        }
        Assertions.assertThat(OutstandingDebtsQuery.Sort.fromId("biggest")).isEmpty();
    }

    @Test
    void anOverviewListsEveryGovernmentAndWhatEachOwesAllTold() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "", id -> NAMES.get(id));

        Assertions.assertThat(overview.governments()).containsExactly(CAPITAL, HARBOUR);
        Assertions.assertThat(overview.owed(CAPITAL)).isEqualTo(30_000L + 7_000L);
        Assertions.assertThat(overview.owed(HARBOUR)).isEqualTo(90_000L + 120_000L);
        Assertions.assertThat(overview.owedAll()).isEqualTo(247_000L);
    }

    @Test
    void anOverviewAddsUpOnlyTheDebtsTheFindMatchesButStillNamesEveryGovernment() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "ced", id -> NAMES.get(id));

        Assertions.assertThat(overview.governments()).containsExactly(CAPITAL, HARBOUR);
        Assertions.assertThat(overview.owedAll()).isEqualTo(7_000L);
        Assertions.assertThat(overview.owed(HARBOUR)).isZero();
    }

    @Test
    void anOverviewsTotalAgreesWithWhatTheQueryMatches() {
        for (String find : List.of("", "o", "ced", "zzz")) {
            assertTotalsAgreeForEveryGovernment(find);
        }
    }

    private static void assertTotalsAgreeForEveryGovernment(String find) {
        for (String government : Arrays.asList(null, CAPITAL, HARBOUR)) {
            long fromQuery = query(find, government, OutstandingDebtsQuery.Sort.OLDEST)
                    .apply(DEBTS, debt -> NAMES.get(debt.debtor()), 10).items().stream()
                    .mapToLong(FineDebt::remainingCents).sum();

            OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, find, id -> NAMES.get(id));
            Assertions.assertThat(government == null ? overview.owedAll() : overview.owed(government))
                    .as("find '%s' in %s", find, government).isEqualTo(fromQuery);
        }
    }

    @Test
    void aGovernmentWithNoDebtsLeftIsNotKept() {
        OutstandingDebtsQuery.Overview overview = OutstandingDebtsQuery.overview(DEBTS, "", id -> NAMES.get(id));

        Assertions.assertThat(overview.kept(CAPITAL)).contains(CAPITAL);
        Assertions.assertThat(overview.kept("gone-government")).isEmpty();
        Assertions.assertThat(overview.kept("")).isEmpty();
    }
}
