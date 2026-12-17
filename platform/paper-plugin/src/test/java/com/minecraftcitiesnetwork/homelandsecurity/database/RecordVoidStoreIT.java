package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoid;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidKind;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedCharge;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidChargeEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidStore;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The void store against a real MySQL: a void is written whole with its charges, reads back with
 * its charge count and the players its charges were on, is marked once its records are erased, and deletes with its charges.
 */
@Testcontainers
class RecordVoidStoreIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final long T0 = 1_712_345_678_000L;
    private static HomelandDatabase database;
    private static RecordVoidStore store;

    @BeforeAll
    static void open() {
        database = TestDatabases.withTables(MARIADB);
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
        VoidedCharge timed = new VoidedCharge(UUID.randomUUID(), alice, Optional.of(caseId), T0 + 7_000L,
                4, OptionalInt.of(25), 840_00L, Optional.of("Murder of Steve"),
                Optional.of(UUID.fromString("0f1c7000-0000-4000-8000-0000000000aa")),
                Optional.of(new ChargeJudgement(31_000L, 0.75D, true, 7_000L)));
        VoidedCharge untimed = new VoidedCharge(UUID.randomUUID(), bob, Optional.of(caseId), T0 + 13_000L,
                2, OptionalInt.empty(), 0L, Optional.empty(), Optional.empty(), Optional.empty());

        store.write(new VoidSnapshot(header, List.of(timed, untimed))).join();

        Assertions.assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(voidUuid))
                .singleElement()
                .isEqualTo(header);
        Assertions.assertThat(store.charges(voidUuid).join()).containsExactly(timed, untimed);

        Assertions.assertThat(store.markRecordsErased(voidUuid).join()).isEqualTo(1);
        Assertions.assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(voidUuid))
                .singleElement()
                .isEqualTo(header.withRecordsErased());

        Assertions.assertThat(store.delete(voidUuid).join()).isEqualTo(1);
        Assertions.assertThat(store.loadAll().join()).noneMatch(recordVoid -> recordVoid.voidUuid().equals(voidUuid));
        Assertions.assertThat(store.charges(voidUuid).join()).isEmpty();
    }

    @Test
    @DisplayName("a void with no charges reads back with a count of none")
    void aVoidWithNoChargesCountsNone() {
        RecordVoid header = new RecordVoid(UUID.randomUUID(), VoidKind.CHARGE, T0 + 59_000L,
                UUID.randomUUID(), "Filed against the wrong player", true, 0, Set.of(), 0, 0, 0L);

        store.write(new VoidSnapshot(header, List.of())).join();

        Assertions.assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(header.voidUuid()))
                .singleElement()
                .isEqualTo(header);
    }

    @Test
    @DisplayName("what a void and its charges were not given is stored as NULL, and what they were given as itself")
    void emptyIsStoredAsNull() {
        UUID caseId = seedCase();
        UUID alice = UUID.randomUUID();
        RecordVoid byHand = new RecordVoid(UUID.randomUUID(), VoidKind.CHARGE, T0 + 61_000L, UUID.randomUUID(),
                "Filed against the wrong player", false, 1, Set.of(alice), 0, 0, 0L);
        VoidedCharge bare = new VoidedCharge(UUID.randomUUID(), alice, Optional.empty(), T0 + 3_000L,
                1, OptionalInt.empty(), 0L, Optional.empty(), Optional.empty(), Optional.empty());
        VoidedCharge full = new VoidedCharge(UUID.randomUUID(), alice, Optional.of(caseId), T0 + 5_000L,
                3, OptionalInt.of(17), 51_00L, Optional.of("Arson"), Optional.of(UUID.randomUUID()),
                Optional.of(new ChargeJudgement(29_000L, 0.5D, false, 11_000L)));
        RecordVoid ofCase = new RecordVoid(UUID.randomUUID(), VoidKind.CASE, caseId, T0 + 63_000L, UUID.randomUUID(),
                "Bystander", true, 1, Set.of(alice), 1, 0, 0L);
        store.write(new VoidSnapshot(byHand, List.of(bare))).join();
        store.write(new VoidSnapshot(ofCase, List.of(full))).join();

        RecordVoidEntity byHandRow = voidRow(byHand.voidUuid());
        Assertions.assertThat(byHandRow.investigationUniqueIdentifier()).isNull();
        Assertions.assertThat(byHandRow.reviewedAtEpochMs()).isNull();
        Assertions.assertThat(byHandRow.reviewedByUniqueIdentifier()).isNull();
        RecordVoidChargeEntity bareRow = chargeRows(byHand.voidUuid()).getFirst();
        Assertions.assertThat(bareRow.investigationUniqueIdentifier()).isNull();
        Assertions.assertThat(bareRow.sentenceMinutes()).isNull();
        Assertions.assertThat(bareRow.fineCents()).isNull();
        Assertions.assertThat(bareRow.reason()).isNull();
        Assertions.assertThat(bareRow.judgedWindowMs()).isNull();
        Assertions.assertThat(bareRow.judgedShare()).isNull();
        Assertions.assertThat(bareRow.judgedDefendOthers()).isNull();
        Assertions.assertThat(bareRow.judgedStepInGraceMs()).isNull();
        Assertions.assertThat(bareRow.victimUniqueIdentifier()).isNull();

        Assertions.assertThat(voidRow(ofCase.voidUuid()).investigationUniqueIdentifier()).isEqualTo(caseId);
        RecordVoidChargeEntity fullRow = chargeRows(ofCase.voidUuid()).getFirst();
        Assertions.assertThat(fullRow.investigationUniqueIdentifier()).isEqualTo(caseId);
        Assertions.assertThat(fullRow.sentenceMinutes()).isEqualTo(17);
        Assertions.assertThat(fullRow.fineCents()).isEqualTo(51_00L);
        Assertions.assertThat(fullRow.reason()).isEqualTo("Arson");
        Assertions.assertThat(fullRow.judgedWindowMs()).isEqualTo(29_000L);
        Assertions.assertThat(fullRow.judgedShare()).isEqualTo(0.5D);
        Assertions.assertThat(fullRow.judgedDefendOthers()).isFalse();
        Assertions.assertThat(fullRow.judgedStepInGraceMs()).isEqualTo(11_000L);
        Assertions.assertThat(fullRow.victimUniqueIdentifier()).isNotNull();
    }

    @Test
    @DisplayName("marking a void upheld stores who and when, and an unreviewed void stores neither")
    void reviewIsStoredOnlyOnceMade() {
        UUID caseId = seedCase();
        UUID reviewer = UUID.randomUUID();
        RecordVoid header = new RecordVoid(UUID.randomUUID(), VoidKind.CASE, caseId, T0 + 65_000L, UUID.randomUUID(),
                "Bystander", true, 0, Set.of(), 0, 0, 0L);
        store.write(new VoidSnapshot(header, List.of())).join();
        Assertions.assertThat(voidRow(header.voidUuid()).reviewedAtEpochMs()).isNull();
        Assertions.assertThat(voidRow(header.voidUuid()).reviewedByUniqueIdentifier()).isNull();

        store.markUpheld(header.voidUuid(), T0 + 66_000L, reviewer).join();

        Assertions.assertThat(voidRow(header.voidUuid()).reviewedAtEpochMs()).isEqualTo(T0 + 66_000L);
        Assertions.assertThat(voidRow(header.voidUuid()).reviewedByUniqueIdentifier()).isEqualTo(reviewer);
        Assertions.assertThat(store.loadAll().join())
                .filteredOn(recordVoid -> recordVoid.voidUuid().equals(header.voidUuid()))
                .singleElement()
                .isEqualTo(header.withUpheld(T0 + 66_000L, reviewer));
    }

    private static RecordVoidEntity voidRow(UUID voidUuid) {
        return database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join().stream()
                .filter(row -> row.voidUuid().equals(voidUuid)).findFirst().orElseThrow();
    }

    private static List<RecordVoidChargeEntity> chargeRows(UUID voidUuid) {
        return database.query(RecordVoidMapper.class, mapper -> mapper.selectCharges(voidUuid)).join();
    }

    private static UUID seedCase() {
        UUID id = UUID.randomUUID();
        database.update(InvestigationMapper.class,
                m -> m.upsert(new InvestigationEntity("Murder of Steve", "SOLVED", T0, "MURDER", id))).join();
        return id;
    }
}
