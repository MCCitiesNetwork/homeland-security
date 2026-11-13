package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.UUID;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Writes a row to a real MySQL and reads it back.
 * <p>
 * {@link net.democracycraft.homelandSecurity.internal.util.database.repo.modules.AttackRowMapperTest}
 * already covers the mapping without a database, and catches a transposed constructor argument far
 * faster. What only a real database can answer is whether the shipped DDL is valid MySQL at all,
 * whether the hand-written SQL names the columns the DDL declares, and whether a column's declared
 * type and length actually hold the values written to it - a {@code DOUBLE} that silently rounds, or
 * a {@code VARCHAR} that truncates a UUID, looks perfect in a pure round trip.
 * <p>
 * The selects build their record by column position, so a column listed out of order here reads
 * into the wrong component: every field gets a distinct value for that reason.
 */
@Testcontainers(disabledWithoutDocker = true)
class AttackPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static HomelandDatabase database;

    @BeforeAll
    static void createEverySchemaTable() {
        database = TestDatabases.withTables(MYSQL);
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
        database.update(InvestigationMapper.class, mapper -> mapper.upsert(new InvestigationRow(
                "Test case", "OPEN", 1_735_689_600_000L, "MURDER", investigationId))).join();
        return investigationId;
    }

    private static void save(AttackRow row) {
        database.update(AttackMapper.class, mapper -> mapper.insertIfAbsent(row)).join();
    }

    private static AttackRow read(UUID attackId) {
        return database.query(AttackMapper.class, mapper -> mapper.selectById(attackId)).join();
    }

    private static AttackRow zombieHit(UUID attackId, UUID investigationId, long timestamp,
                                       double x, double y, double z) {
        return new AttackRow(attackId, investigationId, "ENTITY", timestamp, BOB, OVERWORLD,
                x, y, z, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null);
    }

    @Test
    @DisplayName("an attack cannot be stored without a case to belong to")
    void anAttackCannotBeOrphaned() {
        // The foreign key is the only thing preventing an attack row that no case will ever load.
        // This is what proves it is real.
        assertThatThrownBy(() -> save(zombieHit(UUID.randomUUID(), UUID.randomUUID(), 1_700_000_000_000L, 0, 0, 0)))
                .hasRootCauseInstanceOf(SQLIntegrityConstraintViolationException.class);
    }

    @Test
    @DisplayName("every table is created, in an order the foreign keys accept, and creating them again is harmless")
    void everyTableIsCreatedInAnOrderTheForeignKeysAccept() {
        // MySQL refuses a foreign key whose parent table does not exist yet, so the order in
        // tables.sql matters, and getting it wrong stops the plugin on a fresh install only - never
        // on the developer's machine, where the tables are already there. The container started
        // empty, so the @BeforeAll already proved the first boot; this is the second.
        assertThatCode(() -> database.createTables(TestDatabases.logger()).join()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("an attack row survives a real save and load, column for column")
    void anAttackRowSurvivesTheDatabase() {
        UUID attackId = UUID.randomUUID();
        UUID investigationId = openCase();

        AttackRow row = new AttackRow(attackId, investigationId, "PROJECTILE", 1_735_689_601_000L, BOB,
                OVERWORLD, 128.5, 64.25, -256.75, true, 4.25, true, ALICE, "ARROW",
                new byte[]{10, 20, 30}, new byte[]{40, 50, 60}, 12.5, 45.0, -30.0);
        save(row);

        AttackRow stored = read(attackId);

        // Distinct values throughout, so a column mapped to the wrong one cannot pass.
        assertThat(stored.uniqueIdentifier()).isEqualTo(attackId);
        assertThat(stored.investigationUuid()).isEqualTo(investigationId);
        assertThat(stored.damageType()).isEqualTo("PROJECTILE");
        assertThat(stored.timestampEpochMs()).isEqualTo(1_735_689_601_000L);
        assertThat(stored.victimUuid()).as("victim").isEqualTo(BOB);
        assertThat(stored.world()).isEqualTo(OVERWORLD);
        assertThat(stored.attackXLocation()).isEqualTo(128.5);
        assertThat(stored.attackYLocation()).isEqualTo(64.25);
        assertThat(stored.attackZLocation()).isEqualTo(-256.75);
        assertThat(stored.wasHit()).isTrue();
        assertThat(stored.damage()).isEqualTo(4.25);
        assertThat(stored.wasLethal()).isTrue();
        assertThat(stored.attackerUuid()).as("attacker").isEqualTo(ALICE);
        assertThat(stored.damagerEntityType()).isEqualTo("ARROW");
        assertThat(stored.weaponBytes()).isEqualTo(new byte[]{10, 20, 30});
        assertThat(stored.projectileBytes()).isEqualTo(new byte[]{40, 50, 60});
        assertThat(stored.distance()).isEqualTo(12.5);
        assertThat(stored.yaw()).isEqualTo(45.0);
        assertThat(stored.pitch()).isEqualTo(-30.0);
    }

    @Test
    @DisplayName("the columns a kind of attack does not have read back as null, not as zero")
    void absentColumnsReadBackAsNull() {
        UUID attackId = UUID.randomUUID();
        save(zombieHit(attackId, openCase(), 1_712_345_678_000L, 3.5, 70.0, -9.5));

        AttackRow stored = read(attackId);

        assertThat(stored.attackerUuid()).isNull();
        assertThat(stored.weaponBytes()).isNull();
        assertThat(stored.projectileBytes()).isNull();
        assertThat(stored.distance()).isNull();
        assertThat(stored.yaw()).isNull();
        assertThat(stored.pitch()).isNull();
    }

    @Test
    @DisplayName("saving an attack again leaves the stored row as it is")
    void savingAgainLeavesTheRow() {
        // An attack is written once: the insert skips a row already stored, in one statement, and
        // must neither fail on the key nor overwrite.
        UUID attackId = UUID.randomUUID();
        UUID investigationId = openCase();
        save(zombieHit(attackId, investigationId, 1_712_345_678_000L, 1.5, 2.5, 3.5));

        assertThatCode(() -> save(zombieHit(attackId, investigationId, 1_799_999_999_000L, 9.5, 8.5, 7.5)))
                .doesNotThrowAnyException();
        assertThat(read(attackId).timestampEpochMs()).isEqualTo(1_712_345_678_000L);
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

        assertThat(read(attackId).timestampEpochMs()).isEqualTo(farFuture);
    }

    @Test
    @DisplayName("coordinates keep their precision")
    void coordinatesKeepTheirPrecision() {
        // A FLOAT column would lose these; a DOUBLE keeps them. Which one the DDL emits is not
        // visible from anywhere except a real database.
        UUID attackId = UUID.randomUUID();

        save(zombieHit(attackId, openCase(), 1_712_345_678_000L, 1234567.123456, -64.0625, -7654321.654321));

        AttackRow stored = read(attackId);
        assertThat(stored.attackXLocation()).isEqualTo(1234567.123456);
        assertThat(stored.attackYLocation()).isEqualTo(-64.0625);
        assertThat(stored.attackZLocation()).isEqualTo(-7654321.654321);
    }
}
