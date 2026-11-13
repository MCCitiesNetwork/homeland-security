package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Times.T0;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailInventoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailInventoryRow;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Jail history and the property room in a real MySQL.
 * <p>
 * The latest {@code JAIL} row is the running sentence, so a column that reads back wrong is time a
 * prisoner serves or skips. The property room holds the only copy of what a prisoner was carrying,
 * and its delete is what claims it, so the row count a delete reports decides whether belongings
 * are handed over.
 */
@Testcontainers(disabledWithoutDocker = true)
class JailPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
    }

    @AfterAll
    static void disconnect() {
        database.close();
    }

    @Test
    @DisplayName("a jailing is stored exactly, column for column")
    void aJailingRoundTrips() {
        JailHistoryRow jailing = new JailHistoryRow(named("round-trip-jailing"), ALICE, "JAIL", T0,
                BOB.toString(), "Murder of Steve", "cell-block-a", 3_600_011L, "Escaped custody",
                "Surrendered", 1_800_022L, T0 + 45_033L, true);
        upsert(jailing);

        assertThat(history(jailing.changeUuid())).isEqualTo(jailing);
    }

    @Test
    @DisplayName("a release reads its empty columns back as empty, not as zero or false")
    void aReleaseKeepsItsNulls() {
        JailHistoryRow release = new JailHistoryRow(named("release"), BOB, "RELEASE", T0 + 7_000L,
                null, null, null, null, null, null, null, null, null);
        upsert(release);

        assertThat(history(release.changeUuid())).isEqualTo(release);
    }

    @Test
    @DisplayName("saving a jailing again replaces the row rather than adding one")
    void savingAgainReplacesTheRow() {
        UUID changeUuid = named("replaced-jailing");
        upsert(new JailHistoryRow(changeUuid, ALICE, "JAIL", T0, "officer", "Trespass", "cell-block-b",
                600_000L, null, null, 600_000L, T0, true));
        JailHistoryRow amended = new JailHistoryRow(changeUuid, ALICE, "JAIL", T0, "officer", "Loitering",
                "cell-block-b", 300_044L, null, null, 120_055L, T0 + 9_066L, false);
        upsert(amended);

        List<JailHistoryRow> rows = database.query(JailHistoryMapper.class, JailHistoryMapper::selectAll).join()
                .stream().filter(row -> row.changeUuid().equals(changeUuid)).toList();
        assertThat(rows).containsExactly(amended);
    }

    @Test
    @DisplayName("the shutdown flush writes the sentence clock and nothing else")
    void theShutdownFlushWritesOnlyTheClock() {
        JailHistoryRow jailing = new JailHistoryRow(named("flushed-jailing"), BOB, "JAIL", T0, "officer",
                "Arson", "cell-block-c", 900_077L, null, "Brought in", 900_077L, T0 + 1_000L, true);
        upsert(jailing);

        database.update(JailHistoryMapper.class,
                mapper -> mapper.updateServing(jailing.changeUuid(), 400_088L, T0 + 500_099L, false)).join();

        assertThat(history(jailing.changeUuid())).isEqualTo(new JailHistoryRow(jailing.changeUuid(), BOB, "JAIL",
                T0, "officer", "Arson", "cell-block-c", 900_077L, null, "Brought in", 400_088L, T0 + 500_099L, false));
    }

    @Test
    @DisplayName("a deleted jailing is gone")
    void aDeletedJailingIsGone() {
        JailHistoryRow jailing = new JailHistoryRow(named("deleted-jailing"), ALICE, "RECAPTURE", T0, "officer",
                "Escape", "cell-block-d", null, null, null, null, null, null);
        upsert(jailing);

        database.update(JailHistoryMapper.class, mapper -> mapper.delete(jailing.changeUuid())).join();

        assertThat(history(jailing.changeUuid())).isNull();
    }

    @Test
    @DisplayName("held belongings are stored byte for byte")
    void heldBelongingsRoundTrip() {
        UUID prisoner = named("held-prisoner");
        JailInventoryRow held = new JailInventoryRow(named("held-jailing"), prisoner, "HELD",
                new byte[]{1, 2, 3}, new byte[]{4, 5}, new byte[]{6}, T0 + 11_000L, T0 + 22_000L);
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(held)).join();

        JailInventoryRow loaded = database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join();

        assertThat(loaded).usingRecursiveComparison().isEqualTo(held);
    }

    @Test
    @DisplayName("a marker row reads its missing belongings back as missing")
    void aMarkerRowKeepsItsNulls() {
        UUID prisoner = named("marked-prisoner");
        JailInventoryRow marker = JailInventoryRow.marker(named("marked-jailing"), prisoner, "AWAITING_CONFISCATION");
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(marker)).join();

        JailInventoryRow loaded = database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join();

        assertThat(loaded).usingRecursiveComparison().isEqualTo(marker);
    }

    @Test
    @DisplayName("one prisoner has one row, and only the first delete claims it")
    void onlyTheFirstDeleteClaimsTheBelongings() {
        UUID prisoner = named("claimed-prisoner");
        JailInventoryRow held = new JailInventoryRow(named("first-jailing"), prisoner, "HELD",
                new byte[]{7}, new byte[]{8}, new byte[]{9}, T0, null);
        JailInventoryRow owed = held.withStatus("AWAITING_RETURN").withReleasedAtEpochMs(T0 + 33_000L);
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(held)).join();
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(owed)).join();

        assertThat(database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join())
                .usingRecursiveComparison().isEqualTo(owed);
        assertThat(delete(prisoner)).isEqualTo(1);
        assertThat(delete(prisoner)).isZero();
    }

    private static void upsert(JailHistoryRow row) {
        database.update(JailHistoryMapper.class, mapper -> mapper.upsert(row)).join();
    }

    private static JailHistoryRow history(UUID changeUuid) {
        return database.query(JailHistoryMapper.class, JailHistoryMapper::selectAll).join().stream()
                .filter(row -> row.changeUuid().equals(changeUuid))
                .findFirst()
                .orElse(null);
    }

    private static int delete(UUID prisoner) {
        AtomicInteger removed = new AtomicInteger();
        database.update(JailInventoryMapper.class, mapper -> removed.set(mapper.delete(prisoner))).join();
        return removed.get();
    }
}
