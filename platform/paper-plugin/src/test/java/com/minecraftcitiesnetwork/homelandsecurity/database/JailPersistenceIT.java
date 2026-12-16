package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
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
@Testcontainers
class JailPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
    }

    @AfterAll
    static void disconnect() {
        database.close();
    }

    @Test
    @DisplayName("a jailing is stored exactly, column for column")
    void aJailingRoundTrips() {
        JailHistoryEntity jailing = new JailHistoryEntity(Players.named("round-trip-jailing"), Players.ALICE, "JAIL", Times.T0,
                Players.BOB.toString(), "Murder of Steve", "cell-block-a", 3_600_011L, "Escaped custody",
                "Surrendered", 1_800_022L, Times.T0 + 45_033L, true);
        upsert(jailing);

        Assertions.assertThat(history(jailing.changeUuid())).isEqualTo(jailing);
    }

    @Test
    @DisplayName("a release reads its empty columns back as empty, not as zero or false")
    void aReleaseKeepsItsNulls() {
        JailHistoryEntity release = new JailHistoryEntity(Players.named("release"), Players.BOB, "RELEASE", Times.T0 + 7_000L,
                null, null, null, null, null, null, null, null, null);
        upsert(release);

        Assertions.assertThat(history(release.changeUuid())).isEqualTo(release);
    }

    @Test
    @DisplayName("a recapture and a release store NULL in the serving column, and a jailing stores its boolean")
    void onlyAJailingStoresServing() {
        JailHistoryDto jailing = JailHistoryDto.createJail(Players.ALICE, "player:Officer", "Trespass", "cell-block-a", 600_000L);
        JailHistoryDto recapture = JailHistoryDto.createRecapture(Players.ALICE, "player:Officer", "Escape", "cell-block-a");
        JailHistoryDto release = JailHistoryDto.createRelease(Players.ALICE, "player:Officer", "Served", "cell-block-a", 600_000L);

        for (JailHistoryDto entry : List.of(jailing, recapture, release)) {
            upsert(JailingManagerImp.historyRowOf(entry));
        }

        Assertions.assertThat(history(jailing.changeUuid()).serving()).isTrue();
        Assertions.assertThat(history(recapture.changeUuid()).serving()).isNull();
        Assertions.assertThat(history(release.changeUuid()).serving()).isNull();
        Assertions.assertThat(history(recapture.changeUuid()).remainingMs()).isNull();
        Assertions.assertThat(history(release.changeUuid()).checkpointAtEpochMs()).isNull();
    }

    @Test
    @DisplayName("saving a jailing again replaces the row rather than adding one")
    void savingAgainReplacesTheRow() {
        UUID changeUuid = Players.named("replaced-jailing");
        upsert(new JailHistoryEntity(changeUuid, Players.ALICE, "JAIL", Times.T0, "officer", "Trespass", "cell-block-b",
                600_000L, null, null, 600_000L, Times.T0, true));
        JailHistoryEntity amended = new JailHistoryEntity(changeUuid, Players.ALICE, "JAIL", Times.T0, "officer", "Loitering",
                "cell-block-b", 300_044L, null, null, 120_055L, Times.T0 + 9_066L, false);
        upsert(amended);

        List<JailHistoryEntity> rows = database.query(JailHistoryMapper.class, JailHistoryMapper::selectAll).join()
                .stream().filter(row -> row.changeUuid().equals(changeUuid)).toList();
        Assertions.assertThat(rows).containsExactly(amended);
    }

    @Test
    @DisplayName("the shutdown flush writes the sentence clock and nothing else")
    void theShutdownFlushWritesOnlyTheClock() {
        JailHistoryEntity jailing = new JailHistoryEntity(Players.named("flushed-jailing"), Players.BOB, "JAIL", Times.T0, "officer",
                "Arson", "cell-block-c", 900_077L, null, "Brought in", 900_077L, Times.T0 + 1_000L, true);
        upsert(jailing);

        database.update(JailHistoryMapper.class,
                mapper -> mapper.updateServing(jailing.changeUuid(), 400_088L, Times.T0 + 500_099L, false)).join();

        Assertions.assertThat(history(jailing.changeUuid())).isEqualTo(new JailHistoryEntity(jailing.changeUuid(), Players.BOB, "JAIL",
                Times.T0, "officer", "Arson", "cell-block-c", 900_077L, null, "Brought in", 400_088L, Times.T0 + 500_099L, false));
    }

    @Test
    @DisplayName("a deleted jailing is gone")
    void aDeletedJailingIsGone() {
        JailHistoryEntity jailing = new JailHistoryEntity(Players.named("deleted-jailing"), Players.ALICE, "RECAPTURE", Times.T0, "officer",
                "Escape", "cell-block-d", null, null, null, null, null, null);
        upsert(jailing);

        database.update(JailHistoryMapper.class, mapper -> mapper.delete(jailing.changeUuid())).join();

        Assertions.assertThat(history(jailing.changeUuid())).isNull();
    }

    @Test
    @DisplayName("held belongings are stored byte for byte")
    void heldBelongingsRoundTrip() {
        UUID prisoner = Players.named("held-prisoner");
        JailInventoryEntity held = new JailInventoryEntity(Players.named("held-jailing"), prisoner, "HELD",
                new byte[]{1, 2, 3}, new byte[]{4, 5}, new byte[]{6}, Times.T0 + 11_000L, Times.T0 + 22_000L);
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(held)).join();

        JailInventoryEntity loaded = database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join().orElseThrow();

        Assertions.assertThat(loaded).usingRecursiveComparison().isEqualTo(held);
    }

    @Test
    @DisplayName("a marker row reads its missing belongings back as missing")
    void aMarkerRowKeepsItsNulls() {
        UUID prisoner = Players.named("marked-prisoner");
        JailInventoryEntity marker = JailInventoryEntity.marker(Players.named("marked-jailing"), prisoner, "AWAITING_CONFISCATION");
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(marker)).join();

        JailInventoryEntity loaded = database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join().orElseThrow();

        Assertions.assertThat(loaded).usingRecursiveComparison().isEqualTo(marker);
    }

    @Test
    @DisplayName("one prisoner has one row, and only the first delete claims it")
    void onlyTheFirstDeleteClaimsTheBelongings() {
        UUID prisoner = Players.named("claimed-prisoner");
        JailInventoryEntity held = new JailInventoryEntity(Players.named("first-jailing"), prisoner, "HELD",
                new byte[]{7}, new byte[]{8}, new byte[]{9}, Times.T0, null);
        JailInventoryEntity owed = held.withStatus("AWAITING_RETURN").withReleasedAtEpochMs(Times.T0 + 33_000L);
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(held)).join();
        database.update(JailInventoryMapper.class, mapper -> mapper.upsert(owed)).join();

        Assertions.assertThat(database.query(JailInventoryMapper.class, mapper -> mapper.select(prisoner)).join().orElseThrow())
                .usingRecursiveComparison().isEqualTo(owed);
        Assertions.assertThat(delete(prisoner)).isEqualTo(1);
        Assertions.assertThat(delete(prisoner)).isZero();
    }

    private static void upsert(JailHistoryEntity row) {
        database.update(JailHistoryMapper.class, mapper -> mapper.upsert(row)).join();
    }

    private static JailHistoryEntity history(UUID changeUuid) {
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
