package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.StepInNoticeMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.StepInNoticeEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Writes a row to a real MySQL and reads it back.
 * <p>
 * {@link com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackRowMapperTest}
 * already covers the mapping without a database, and catches a transposed constructor argument far
 * faster. What only a real database can answer is whether the shipped DDL is valid MySQL at all,
 * whether the hand-written SQL names the columns the DDL declares, and whether a column's declared
 * type and length actually hold the values written to it - a {@code DOUBLE} that silently rounds, or
 * a {@code VARCHAR} that truncates a UUID, looks perfect in a pure round trip.
 * <p>
 * The selects build their record by column position, so a column listed out of order here reads
 * into the wrong component: every field gets a distinct value for that reason.
 */
@Testcontainers
class AttackPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;

    @BeforeAll
    static void createEverySchemaTable() {
        database = TestDatabases.withTables(MARIADB);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    /**
     * An attack belongs to a case. The foreign key means one cannot be stored without its parent, so
     * every test that writes an attack has to open a case for it first - exactly as the plugin does.
     */
    private static UUID openCase() {
        UUID investigationId = UUID.randomUUID();
        database.update(InvestigationMapper.class, mapper -> mapper.upsert(new InvestigationEntity(
                "Test case", "OPEN", 1_735_689_600_000L, "MURDER", investigationId))).join();
        return investigationId;
    }

    private static void save(AttackEntity row) {
        database.update(AttackMapper.class, mapper -> mapper.insertIfAbsent(row)).join();
    }

    private static AttackEntity read(UUID attackId) {
        return database.query(AttackMapper.class, mapper -> mapper.selectById(attackId)).join().orElseThrow();
    }

    private static AttackEntity zombieHit(UUID attackId, UUID investigationId, long timestamp,
                                       double x, double y, double z) {
        return new AttackEntity(attackId, investigationId, "ENTITY", timestamp, Players.BOB, Players.OVERWORLD,
                x, y, z, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("hits in the same second come back in the order they were dealt, whatever their ids")
    void hitsInOneSecondKeepTheOrderTheyWereDealtIn() {
        UUID investigationId = openCase();
        // The ids sort against the order dealt: read by id, the way they once were, these swap.
        UUID first = UUID.fromString("ffffffff-0000-4000-8000-000000000001");
        UUID second = UUID.fromString("00000000-0000-4000-8000-000000000002");
        save(new AttackEntity(second, investigationId, "ENTITY", 1_735_689_601_000L, Players.BOB, Players.OVERWORLD,
                1, 2, 3, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null, 1, null, null, null, null, null));
        save(new AttackEntity(first, investigationId, "ENTITY", 1_735_689_601_000L, Players.BOB, Players.OVERWORLD,
                4, 5, 6, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null, 0, null, null, null, null, null));

        List<AttackEntity> read = database.query(AttackMapper.class,
                mapper -> mapper.selectIn(CaseScope.one(investigationId))).join();

        Assertions.assertThat(read).extracting(AttackEntity::uniqueIdentifier).containsExactly(first, second);
    }

    @Test
    @DisplayName("who was told they may step in survives a real save and load, column for column")
    void aStepInNoticeSurvivesTheDatabase() {
        UUID investigationId = openCase();
        StepInNoticeEntity row = new StepInNoticeEntity(investigationId, Players.ALICE, Players.BOB,
                UUID.fromString("c0ffee00-0000-4000-8000-00000000000c"), 1_735_689_602_000L, 3, 5, 7);

        database.update(StepInNoticeMapper.class, mapper -> mapper.insertIfAbsent(row)).join();
        database.update(StepInNoticeMapper.class, mapper -> mapper.insertIfAbsent(row)).join();

        Assertions.assertThat(database.query(StepInNoticeMapper.class, mapper -> mapper.selectIn(CaseScope.one(investigationId))).join())
                .as("told once, however often it is written; three distinct lives, so a swap of two cannot pass")
                .containsExactly(row);
    }

    @Test
    @DisplayName("an attack cannot be stored without a case to belong to")
    void anAttackCannotBeOrphaned() {
        // The foreign key is the only thing preventing an attack row that no case will ever load.
        // This is what proves it is real.
        Assertions.assertThatThrownBy(() -> save(zombieHit(UUID.randomUUID(), UUID.randomUUID(), 1_700_000_000_000L, 0, 0, 0)))
                .hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    @Test
    @DisplayName("every table is created, in an order the foreign keys accept, and creating them again is harmless")
    void everyTableIsCreatedInAnOrderTheForeignKeysAccept() {
        // MySQL refuses a foreign key whose parent table does not exist yet, so the order in
        // tables.sql matters, and getting it wrong stops the plugin on a fresh install only - never
        // on the developer's machine, where the tables are already there. The container started
        // empty, so the @BeforeAll already proved the first boot; this is the second.
        Assertions.assertThatCode(() -> database.createTables().join()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("an attack row survives a real save and load, column for column")
    void anAttackRowSurvivesTheDatabase() {
        UUID attackId = UUID.randomUUID();
        UUID investigationId = openCase();

        AttackEntity row = new AttackEntity(attackId, investigationId, "PROJECTILE", 1_735_689_601_000L, Players.BOB,
                Players.OVERWORLD, 128.5, 64.25, -256.75, true, 4.25, true, Players.ALICE, "ARROW",
                new byte[]{10, 20, 30}, new byte[]{40, 50, 60}, 12.5, 45.0, -30.0, 7,
                UUID.fromString("0a11ce00-0000-4000-8000-00000000000a"),
                UUID.fromString("0b0b0000-0000-4000-8000-00000000000b"), "CONSENT", 2, 3);
        save(row);

        AttackEntity stored = read(attackId);

        // Distinct values throughout, so a column mapped to the wrong one cannot pass.
        Assertions.assertThat(stored.uniqueIdentifier()).isEqualTo(attackId);
        Assertions.assertThat(stored.investigationUuid()).isEqualTo(investigationId);
        Assertions.assertThat(stored.damageType()).isEqualTo("PROJECTILE");
        Assertions.assertThat(stored.timestampEpochMs()).isEqualTo(1_735_689_601_000L);
        Assertions.assertThat(stored.victimUuid()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(stored.world()).isEqualTo(Players.OVERWORLD);
        Assertions.assertThat(stored.attackXLocation()).isEqualTo(128.5);
        Assertions.assertThat(stored.attackYLocation()).isEqualTo(64.25);
        Assertions.assertThat(stored.attackZLocation()).isEqualTo(-256.75);
        Assertions.assertThat(stored.wasHit()).isTrue();
        Assertions.assertThat(stored.damage()).isEqualTo(4.25);
        Assertions.assertThat(stored.dealtOrder()).isEqualTo(7);
        Assertions.assertThat(stored.answeringAttackerUuid()).isEqualTo(UUID.fromString("0a11ce00-0000-4000-8000-00000000000a"));
        Assertions.assertThat(stored.answeringVictimUuid()).isEqualTo(UUID.fromString("0b0b0000-0000-4000-8000-00000000000b"));
        Assertions.assertThat(stored.lawfulness()).isEqualTo("CONSENT");
        Assertions.assertThat(stored.wasLethal()).isTrue();
        Assertions.assertThat(stored.attackerUuid()).as("attacker").isEqualTo(Players.ALICE);
        Assertions.assertThat(stored.damagerEntityType()).isEqualTo("ARROW");
        Assertions.assertThat(stored.weaponBytes()).isEqualTo(new byte[]{10, 20, 30});
        Assertions.assertThat(stored.projectileBytes()).isEqualTo(new byte[]{40, 50, 60});
        Assertions.assertThat(stored.distance()).isEqualTo(12.5);
        Assertions.assertThat(stored.yaw()).isEqualTo(45.0);
        Assertions.assertThat(stored.pitch()).isEqualTo(-30.0);
        // Two distinct lives, so the two columns swapped cannot pass.
        Assertions.assertThat(stored.attackerLife()).isEqualTo(2);
        Assertions.assertThat(stored.victimSideLife()).isEqualTo(3);
    }

    @Test
    @DisplayName("the columns a kind of attack does not have read back as null, not as zero")
    void absentColumnsReadBackAsNull() {
        UUID attackId = UUID.randomUUID();
        save(zombieHit(attackId, openCase(), 1_712_345_678_000L, 3.5, 70.0, -9.5));

        AttackEntity stored = read(attackId);

        Assertions.assertThat(stored.attackerUuid()).isNull();
        Assertions.assertThat(stored.weaponBytes()).isNull();
        Assertions.assertThat(stored.projectileBytes()).isNull();
        Assertions.assertThat(stored.distance()).isNull();
        Assertions.assertThat(stored.yaw()).isNull();
        Assertions.assertThat(stored.pitch()).isNull();
    }

    @Test
    @DisplayName("saving an attack again leaves the stored row as it is")
    void savingAgainLeavesTheRow() {
        // An attack is written once: the insert skips a row already stored, in one statement, and
        // must neither fail on the key nor overwrite.
        UUID attackId = UUID.randomUUID();
        UUID investigationId = openCase();
        save(zombieHit(attackId, investigationId, 1_712_345_678_000L, 1.5, 2.5, 3.5));

        Assertions.assertThatCode(() -> save(zombieHit(attackId, investigationId, 1_799_999_999_000L, 9.5, 8.5, 7.5)))
                .doesNotThrowAnyException();
        Assertions.assertThat(read(attackId).timestampEpochMs()).isEqualTo(1_712_345_678_000L);
    }

    @Test
    @DisplayName("a timestamp is not truncated by its column type")
    void aTimestampIsNotTruncated() {
        // BIGINT, not INT. An epoch in milliseconds passed 2^31 in 1970, so an INT column would
        // wrap every timestamp written to it - and a pure round trip through the mapper would still
        // pass, because it never touches the column.
        UUID attackId = UUID.randomUUID();
        long farFuture = 4_102_444_800_000L; // 2100-01-01

        save(zombieHit(attackId, openCase(), farFuture, 0, 0, 0));

        Assertions.assertThat(read(attackId).timestampEpochMs()).isEqualTo(farFuture);
    }

    @Test
    @DisplayName("coordinates keep their precision")
    void coordinatesKeepTheirPrecision() {
        // A FLOAT column would lose these; a DOUBLE keeps them. Which one the DDL emits is not
        // visible from anywhere except a real database.
        UUID attackId = UUID.randomUUID();

        save(zombieHit(attackId, openCase(), 1_712_345_678_000L, 1234567.123456, -64.0625, -7654321.654321));

        AttackEntity stored = read(attackId);
        Assertions.assertThat(stored.attackXLocation()).isEqualTo(1234567.123456);
        Assertions.assertThat(stored.attackYLocation()).isEqualTo(-64.0625);
        Assertions.assertThat(stored.attackZLocation()).isEqualTo(-7654321.654321);
    }
}
