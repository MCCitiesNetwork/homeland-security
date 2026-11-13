package net.democracycraft.homelandSecurity.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidKind;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidSnapshot;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidedCharge;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.RecordVoidStore;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The void store against a real MySQL: a void is written whole with its charges, reads back with
 * its charge count and the players its charges were on, is marked once its records are erased, and deletes with its charges.
 */
@Testcontainers(disabledWithoutDocker = true)
class RecordVoidStoreIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final long T0 = 1_712_345_678_000L;
    private static HomelandDatabase database;
    private static RecordVoidStore store;

    @BeforeAll
    static void open() {
        database = TestDatabases.withTables(MYSQL);
        store = new RecordVoidStore(database);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("a void written with two charges reads back whole, is marked erased, and deletes with its charges")
    void aVoidRoundTripsThroughTheStore() {
        UUID caseId = seedCase();
        UUID voidUuid = UUID.randomUUID();
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        RecordVoid header = new RecordVoid(voidUuid, VoidKind.CASE, caseId, T0 + 41_000L, UUID.randomUUID(),
                "Bystander named by the old blame rule", false, 2, Set.of(alice, bob), 3, 1, 1_234_56L);
        VoidedCharge timed = new VoidedCharge(UUID.randomUUID(), alice, caseId, T0 + 7_000L,
                4, 25, 840_00L, "Murder of Steve");
        VoidedCharge untimed = new VoidedCharge(UUID.randomUUID(), bob, caseId, T0 + 13_000L,
                2, null, 0L, null);

        store.write(new VoidSnapshot(header, List.of(timed, untimed))).join();

        assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(voidUuid))
                .singleElement()
                .isEqualTo(header);
        assertThat(store.charges(voidUuid).join()).containsExactly(timed, untimed);

        assertThat(store.markRecordsErased(voidUuid).join()).isEqualTo(1);
        assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(voidUuid))
                .singleElement()
                .isEqualTo(header.withRecordsErased());

        assertThat(store.delete(voidUuid).join()).isEqualTo(1);
        assertThat(store.loadAll().join()).noneMatch(recordVoid -> recordVoid.voidUuid().equals(voidUuid));
        assertThat(store.charges(voidUuid).join()).isEmpty();
    }

    @Test
    @DisplayName("a void with no charges reads back with a count of none")
    void aVoidWithNoChargesCountsNone() {
        RecordVoid header = new RecordVoid(UUID.randomUUID(), VoidKind.CHARGE, null, T0 + 59_000L,
                UUID.randomUUID(), "Filed against the wrong player", true, 0, Set.of(), 0, 0, 0L);

        store.write(new VoidSnapshot(header, List.of())).join();

        assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(header.voidUuid()))
                .singleElement()
                .isEqualTo(header);
    }

    private static UUID seedCase() {
        UUID id = UUID.randomUUID();
        database.update(InvestigationMapper.class,
                m -> m.upsert(new InvestigationRow("Murder of Steve", "SOLVED", T0, "MURDER", id))).join();
        return id;
    }
}
