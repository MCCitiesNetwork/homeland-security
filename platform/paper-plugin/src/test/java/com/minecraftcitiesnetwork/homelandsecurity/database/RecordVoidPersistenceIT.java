package com.minecraftcitiesnetwork.homelandsecurity.database;

import org.assertj.core.api.Assertions;

import java.util.UUID;
import java.util.concurrent.CompletionException;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidChargeEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidChargeHolderEntity;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Voids and the charges they took off, in a real MySQL.
 * <p>
 * A void is written once and never changed, except to note that its records were erased. A charge
 * can be in one void only, so a second void of the same charge fails whole. Deleting a case takes
 * every void that names it.
 */
@Testcontainers
class RecordVoidPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final long T0 = 1_712_345_678_000L;
    private static HomelandDatabase database;

    @BeforeAll
    static void open() {
        database = TestDatabases.withTables(MARIADB);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("a void and its charges read back exactly as written")
    void aVoidRoundTrips() {
        UUID caseId = seedCase();
        RecordVoidEntity written = new RecordVoidEntity(UUID.randomUUID(), "CASE", caseId, T0 + 11,
                UUID.randomUUID(), "Bystander named by the old blame rule", false, 2, 1, 42_00L, null, null);
        RecordVoidChargeEntity timed = new RecordVoidChargeEntity(UUID.randomUUID(), written.voidUuid(),
                UUID.randomUUID(), caseId, T0 + 3, 2, 15, 840_00L, "Murder of Steve",
                31_000L, 0.75D, true, 7_000L, UUID.fromString("0f1c7000-0000-4000-8000-0000000000aa"));
        RecordVoidChargeEntity untimed = new RecordVoidChargeEntity(UUID.randomUUID(), written.voidUuid(),
                UUID.randomUUID(), null, T0 + 7, 3, null, null, null, null, null, null, null, null);

        database.transaction(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            mapper.insertVoid(written);
            mapper.insertCharge(timed);
            mapper.insertCharge(untimed);
        }).join();

        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .contains(written);
        Assertions.assertThat(database.query(RecordVoidMapper.class, m -> m.selectCharges(written.voidUuid())).join())
                .containsExactly(timed, untimed);
        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectChargeHolders).join())
                .filteredOn(row -> row.voidUuid().equals(written.voidUuid()))
                .containsExactlyInAnyOrder(
                        new VoidChargeHolderEntity(written.voidUuid(), timed.criminalUniqueIdentifier()),
                        new VoidChargeHolderEntity(written.voidUuid(), untimed.criminalUniqueIdentifier()));
        Assertions.assertThat(database.write(RecordVoidMapper.class, m -> m.markRecordsErased(written.voidUuid())).join())
                .isEqualTo(1);
        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .filteredOn(row -> row.voidUuid().equals(written.voidUuid()))
                .singleElement().extracting(RecordVoidEntity::recordsErased).isEqualTo(true);
    }

    @Test
    @DisplayName("a reviewed void reads back with who upheld it and when")
    void aReviewRoundTrips() {
        RecordVoidEntity written = new RecordVoidEntity(UUID.randomUUID(), "CHARGE", null, T0 + 13,
                UUID.randomUUID(), "Filed against the wrong player", true, 4, 3, 17_00L, T0 + 29, UUID.randomUUID());

        database.transaction(session -> session.getMapper(RecordVoidMapper.class).insertVoid(written)).join();

        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .contains(written);
    }

    @Test
    @DisplayName("a void is marked upheld once; a second mark changes nothing")
    void aVoidIsUpheldOnce() {
        RecordVoidEntity written = chargeVoid(null);
        UUID reviewer = UUID.randomUUID();
        UUID lateReviewer = UUID.randomUUID();
        database.transaction(session -> session.getMapper(RecordVoidMapper.class).insertVoid(written)).join();

        Assertions.assertThat(database.write(RecordVoidMapper.class, m -> m.markUpheld(written.voidUuid(), T0 + 31, reviewer))
                .join()).isEqualTo(1);
        Assertions.assertThat(database.write(RecordVoidMapper.class,
                m -> m.markUpheld(written.voidUuid(), T0 + 37, lateReviewer)).join()).isEqualTo(0);
        Assertions.assertThat(database.write(RecordVoidMapper.class, m -> m.markUpheld(UUID.randomUUID(), T0 + 41, reviewer))
                .join()).as("a void that is gone").isEqualTo(0);

        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .filteredOn(row -> row.voidUuid().equals(written.voidUuid()))
                .singleElement()
                .satisfies(row -> {
                    Assertions.assertThat(row.reviewedAtEpochMs()).isEqualTo(T0 + 31);
                    Assertions.assertThat(row.reviewedByUniqueIdentifier()).isEqualTo(reviewer);
                });
    }

    @Test
    @DisplayName("a charge already in a void cannot go into a second one")
    void aChargeIsInOneVoid() {
        RecordVoidEntity first = chargeVoid(null);
        RecordVoidEntity second = chargeVoid(null);
        UUID charge = UUID.randomUUID();
        database.transaction(session -> {
            session.getMapper(RecordVoidMapper.class).insertVoid(first);
            session.getMapper(RecordVoidMapper.class).insertCharge(chargeRow(charge, first.voidUuid()));
        }).join();

        Assertions.assertThatThrownBy(() -> database.transaction(session -> {
            session.getMapper(RecordVoidMapper.class).insertVoid(second);
            session.getMapper(RecordVoidMapper.class).insertCharge(chargeRow(charge, second.voidUuid()));
        }).join()).isInstanceOf(CompletionException.class);
        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .noneMatch(row -> row.voidUuid().equals(second.voidUuid()));
    }

    @Test
    @DisplayName("deleting a case deletes its voids, case and charge alike, with their charges")
    void deletingACaseTakesItsVoids() {
        UUID caseId = seedCase();
        RecordVoidEntity caseVoid = new RecordVoidEntity(UUID.randomUUID(), "CASE", caseId, T0 + 5,
                UUID.randomUUID(), "Wrong case", true, 0, 0, 0L, null, null);
        RecordVoidEntity chargeVoid = chargeVoid(caseId);
        database.transaction(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            mapper.insertVoid(caseVoid);
            mapper.insertVoid(chargeVoid);
            mapper.insertCharge(chargeRow(UUID.randomUUID(), chargeVoid.voidUuid()));
        }).join();

        database.update(InvestigationMapper.class, m -> m.deleteById(caseId)).join();

        Assertions.assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .noneMatch(row -> caseId.equals(row.investigationUniqueIdentifier()));
        Assertions.assertThat(database.query(RecordVoidMapper.class, m -> m.selectCharges(chargeVoid.voidUuid())).join())
                .isEmpty();
    }

    private static UUID seedCase() {
        UUID id = UUID.randomUUID();
        database.update(InvestigationMapper.class,
                m -> m.upsert(new InvestigationEntity("Murder of Steve", "SOLVED", T0, "MURDER", id))).join();
        return id;
    }

    private static RecordVoidEntity chargeVoid(@Nullable UUID caseId) {
        return new RecordVoidEntity(UUID.randomUUID(), "CHARGE", caseId, T0 + 9, UUID.randomUUID(),
                "Wrong suspect", true, 1, 0, 0L, null, null);
    }

    private static RecordVoidChargeEntity chargeRow(UUID charge, UUID voidUuid) {
        return new RecordVoidChargeEntity(charge, voidUuid, UUID.randomUUID(), null, T0 + 1, 1, 10, null, "Assault",
                null, null, null, null, null);
    }
}
