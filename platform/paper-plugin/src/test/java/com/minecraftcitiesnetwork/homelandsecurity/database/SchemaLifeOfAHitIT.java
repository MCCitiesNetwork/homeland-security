package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV12;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV13;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV14;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.SqlScripts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackMapper;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * V12 adds {@code Attack.attackerLife}, which life of whoever answers for a hit its harm was begun in,
 * and {@code Attack.victimSideLife}, which life of whoever's side it is on it lands on. It must add both columns to a table from before it, leave every row
 * there NULL - not recorded - and be safe on a database with no tables yet, on one that already has both,
 * and on one that has only the first.
 */
@Testcontainers
class SchemaLifeOfAHitIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final Logger LOGGER = Loggers.quiet(SchemaLifeOfAHitIT.class.getName());

    private static final String CASE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String ATTACK_ID = "22222222-3333-4444-5555-666666666666";
    private static final String V12 = "sql/migrations/V12__record_the_life_of_a_hit.sql";
    private static final Path ROLLBACK = Modules.root().resolve("docs/database/V10-rollback.sql");
    private static final String ALICE = "a11ce000-0000-4000-8000-00000000000a";
    private static final String BOB = "b0b00000-0000-4000-8000-00000000000b";
    private static final String CARL = "ca710000-0000-4000-8000-00000000000c";

    @BeforeEach
    void resetSchema() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String table : column(connection,
                    "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()")) {
                statement.execute("DROP TABLE IF EXISTS `" + table + "`");
            }
        }
    }

    @Test
    @DisplayName("a database from before V12 gains the columns and the notices' key, its hits and notices not recorded, as a new one has them")
    void theColumnIsAddedAndOldHitsAreNotRecorded() throws Exception {
        boot();
        String fresh = attackTable();
        String freshNotices = noticeTable();
        resetSchema();

        asItWasBeforeV12();
        insertAHitFromBefore();
        migrate();

        Assertions.assertThat(attackTable()).isEqualTo(fresh);
        Assertions.assertThat(noticeTable()).isEqualTo(freshNotices);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT IFNULL(`attackerLife`, 'NULL') FROM `Attack`")).containsExactly("NULL");
            Assertions.assertThat(column(connection, "SELECT IFNULL(`victimSideLife`, 'NULL') FROM `Attack`")).containsExactly("NULL");
            Assertions.assertThat(column(connection, "SELECT CONCAT(IFNULL(`attackerLife`, 'NULL'), IFNULL(`victimLife`, 'NULL'),"
                    + " IFNULL(`bystanderLife`, 'NULL')) FROM `StepInNotice`")).containsExactly("NULLNULLNULL");
            Assertions.assertThat(column(connection, "SELECT MAX(`version`) FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "`"))
                    .containsExactly("14");
        }
        try (HomelandDatabase database = TestDatabases.open(MARIADB)) {
            List<AttackEntity> read = database.query(AttackMapper.class, mapper -> mapper.selectIn(CaseScope.one(UUID.fromString(CASE_ID)))).join();
            Assertions.assertThat(read).singleElement().satisfies(row ->
                    Assertions.assertThat(row.storedAttackerLife().isEmpty() && row.storedVictimSideLife().isEmpty())
                            .as("judged as it always was").isTrue());
        }
    }

    @Test
    @DisplayName("run again where the column is already there, it changes nothing")
    void aSecondRunDoesNothing() throws Exception {
        boot();
        String once = attackTable();

        try (Connection connection = connect()) {
            SqlScripts.run(connection, Modules.mainResource(V12));
        }

        Assertions.assertThat(attackTable()).isEqualTo(once);
    }

    @Test
    @DisplayName("run where only the first column is there, it adds the second and leaves the first alone")
    void eachColumnIsAddedOnItsOwn() throws Exception {
        boot();
        String fresh = attackTable();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE `Attack` DROP COLUMN `victimSideLife`");
            SqlScripts.run(connection, Modules.mainResource(V12));
        }

        Assertions.assertThat(attackTable()).isEqualTo(fresh);
    }

    @Test
    @DisplayName("run where the notices have one life of three and their old key, it adds the rest and widens the key")
    void theNoticesAreCompletedOnTheirOwn() throws Exception {
        boot();
        String fresh = noticeTable();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE `StepInNotice` DROP COLUMN `victimLife`, DROP COLUMN `bystanderLife`,"
                    + " DROP PRIMARY KEY, ADD PRIMARY KEY (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`)");
            SqlScripts.run(connection, Modules.mainResource(V12));
        }

        Assertions.assertThat(noticeTable()).isEqualTo(fresh);
    }

    @Test
    @DisplayName("once the key is widened, a bystander told twice about the same attack keeps both notices")
    void aBystanderToldTwiceKeepsBoth() throws Exception {
        boot();
        insertAHitFromBefore();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO `StepInNotice` (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`,"
                    + " `toldAtEpochMs`, `attackerLife`, `victimLife`, `bystanderLife`) VALUES ('" + CASE_ID + "', '" + ALICE + "', '"
                    + BOB + "', '" + CARL + "', 1700000009000, 0, 0, 1)");
            Assertions.assertThat(column(connection, "SELECT COUNT(*) FROM `StepInNotice`")).containsExactly("2");
        }
    }

    @Test
    @DisplayName("the shipped rollback script, run with a bystander told twice, keeps the earliest telling")
    void theUndoKeepsTheEarliestTelling() throws Exception {
        boot();
        insertAHitFromBefore();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO `StepInNotice` (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`,"
                    + " `toldAtEpochMs`, `attackerLife`, `victimLife`, `bystanderLife`) VALUES ('" + CASE_ID + "', '" + ALICE + "', '"
                    + BOB + "', '" + CARL + "', 1700000009000, 0, 0, 1)");
            // The script an operator runs, not a copy of it: it goes back past V10 as well, so the
            // notices are read under their old names.
            SqlScripts.run(connection, ROLLBACK);
            Assertions.assertThat(column(connection, "SELECT `told_at_epoch_ms` FROM `step_in_notices`")).containsExactly("1700000002000");
        }
    }

    @Test
    @DisplayName("run before the tables exist, as on a brand-new server, it does nothing and fails nothing")
    void aDatabaseWithNoTablesIsLeftAlone() throws Exception {
        try (Connection connection = connect()) {
            Assertions.assertThatCode(() -> SqlScripts.run(connection, Modules.mainResource(V12))).doesNotThrowAnyException();
            Assertions.assertThat(column(connection,
                    "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack'")).isEmpty();
        }
    }

    /** Migrates and creates the tables, in the order the plugin's boot does. */
    private static void boot() throws Exception {
        try (HomelandDatabase database = TestDatabases.open(MARIADB)) {
            new HomelandSecuritySchemaMigrator().migrate(database.dataSource(), LOGGER);
            database.createTables().join();
        }
    }

    private static void migrate() throws Exception {
        try (HomelandDatabase database = TestDatabases.open(MARIADB)) {
            new HomelandSecuritySchemaMigrator().migrate(database.dataSource(), LOGGER);
        }
    }

    /** The tables as a server that has run V1 to V11 has them: neither column, and neither 12 nor 13 recorded. */
    private static void asItWasBeforeV12() throws Exception {
        boot();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            UndoV14.run(statement);
            UndoV13.run(statement);
            UndoV12.run(statement);
            statement.execute("DELETE FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "` WHERE `version` >= 12");
        }
    }

    private static void insertAHitFromBefore() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO `Investigation` (`titlePlainText`, `status`, `createdAtEpochMs`,"
                    + " `investigationType`, `investigationUniqueIdentifier`)"
                    + " VALUES ('A case', 'OPEN', 1700000000123, 'MURDER', '" + CASE_ID + "')");
            statement.execute("INSERT INTO `Attack` (`uniqueIdentifier`, `investigationUuid`, `damageType`, `timestampEpochMs`,"
                    + " `victimUuid`, `world`, `attackXLocation`, `attackYLocation`, `attackZLocation`, `wasHit`, `damage`,"
                    + " `wasLethal`, `damagerEntityType`) VALUES ('" + ATTACK_ID + "', '" + CASE_ID + "', 'ENTITY', 1700000001000,"
                    + " 'b0b00000-0000-4000-8000-00000000000b', 'aaaaaaaa-0000-4000-8000-00000000000a', 1.5, 64.0, -2.5, 1, 3.0, 0, 'ZOMBIE')");
            statement.execute("INSERT INTO `StepInNotice` (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`,"
                    + " `toldAtEpochMs`) VALUES ('" + CASE_ID + "', '" + ALICE + "', '" + BOB + "', '" + CARL + "', 1700000002000)");
        }
    }

    private static String noticeTable() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SHOW CREATE TABLE `StepInNotice`")) {
            rows.next();
            return rows.getString(2);
        }
    }

    private static String attackTable() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SHOW CREATE TABLE `Attack`")) {
            rows.next();
            return rows.getString(2);
        }
    }

    private static List<String> column(Connection connection, String sql) throws Exception {
        List<String> values = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                values.add(rows.getString(1));
            }
        }
        return values;
    }

    private static Connection connect() throws Exception {
        return DriverManager.getConnection(MARIADB.getJdbcUrl(), MARIADB.getUsername(), MARIADB.getPassword());
    }
}
