package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import org.junit.jupiter.api.Test;

/**
 * The order of the Emergency calls list and what a row binds, over four calls with distinct times,
 * places and reporters.
 */
class EmergencyCallsQueryTest {

    private static final long MINUTE_MS = 60_000L;
    private static final long BASE_MS = 1_700_000_000_000L;

    /** Made at minute 3. */
    private static final EmergencyCall ALDER = call("Alder", "world", 101, 64, -202, BASE_MS + 3 * MINUTE_MS);
    /** Made at minute 9, the newest. */
    private static final EmergencyCall BIRCH = call("Birch", "world_nether", -33, 70, 44, BASE_MS + 9 * MINUTE_MS);
    /** Made at minute 1, the oldest. */
    private static final EmergencyCall CEDAR = call("Cedar", "spawn", 5, 12, 6, BASE_MS + MINUTE_MS);
    /** Made at minute 6. */
    private static final EmergencyCall DOGWOOD = call("Dogwood", "world", 870, 81, 3_310, BASE_MS + 6 * MINUTE_MS);

    private static final List<EmergencyCall> CALLS = List.of(ALDER, BIRCH, CEDAR, DOGWOOD);

    private static EmergencyCall call(String name, String world, int x, int y, int z, long reportedAt) {
        return new EmergencyCall(UUID.nameUUIDFromBytes(("report-" + name).getBytes()),
                UUID.nameUUIDFromBytes(("case-" + name).getBytes()),
                UUID.nameUUIDFromBytes(("reporter-" + name).getBytes()), world, x, y, z, reportedAt);
    }

    private static List<EmergencyCall> run(int page, int pageSize) {
        ListPage<EmergencyCall> shown = EmergencyCallsQuery.of(page).apply(CALLS, _ -> "", pageSize);
        return shown.items();
    }

    @Test
    void listsTheNewestCallFirst() {
        Assertions.assertThat(run(1, 10)).containsExactly(BIRCH, DOGWOOD, ALDER, CEDAR);
    }

    @Test
    void pagesKeepTheNewestFirstOrder() {
        Assertions.assertThat(run(1, 3)).containsExactly(BIRCH, DOGWOOD, ALDER);
        Assertions.assertThat(run(2, 3)).containsExactly(CEDAR);
    }

    @Test
    void callsMadeInTheSameMillisecondKeepOneOrder() {
        EmergencyCall first = new EmergencyCall(new UUID(0L, 1L), new UUID(0L, 11L), new UUID(0L, 21L),
                "world", 1, 2, 3, BASE_MS);
        EmergencyCall second = new EmergencyCall(new UUID(0L, 2L), new UUID(0L, 12L), new UUID(0L, 22L),
                "world", 4, 5, 6, BASE_MS);

        Assertions.assertThat(EmergencyCallsQuery.of(1).apply(List.of(second, first), _ -> "", 10).items())
                .containsExactly(first, second);
        Assertions.assertThat(EmergencyCallsQuery.of(1).apply(List.of(first, second), _ -> "", 10).items())
                .containsExactly(first, second);
    }

    @Test
    void aRowBindsTheReporterThePlaceAndTheAge() {
        Assertions.assertThat(EmergencyCallsQuery.rowValues(DOGWOOD, "Dogwood", "4 minutes ago"))
                .containsOnly(
                        Assertions.entry("%reporter%", "Dogwood"),
                        Assertions.entry("%world%", "world"),
                        Assertions.entry("%x%", "870"),
                        Assertions.entry("%y%", "81"),
                        Assertions.entry("%z%", "3310"),
                        Assertions.entry("%age%", "4 minutes ago"),
                        Assertions.entry("%report%", CaseReference.label(DOGWOOD.reportId())),
                        Assertions.entry("%reference%", CaseReference.label(DOGWOOD.caseId())));
    }
}
