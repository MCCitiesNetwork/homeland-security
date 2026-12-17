package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.SqlScripts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV13;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV14;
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
import java.util.logging.Logger;

/**
 * V13 turns {@code Attack.lawful}, whether a hit was no crime, into {@code Attack.lawfulness}, why it
 * was. A row that said no becomes a crime, one that said yes becomes unknown, since the reason was
 * never kept, and one that said nothing stays NULL. It must be safe on a database with no tables yet
 * and on one it has already run on, and the rollback must give the yes or no back.
 */
@Testcontainers
class SchemaLawfulnessIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final Logger LOGGER = Loggers.quiet(SchemaLawfulnessIT.class.getName());

    private static final String CASE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String V13 = "sql/migrations/V13__store_why_a_hit_was_no_crime.sql";
    private static final Path ROLLBACK = Modules.root().resolve("docs/database/V10-rollback.sql");
    private static final String BOB = "b0b00000-0000-4000-8000-00000000000b";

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
    @DisplayName("a database from before V13 keeps each hit's answer: no is a crime, yes is unknown, nothing stays nothing")
    void theReasonIsFilledFromTheOldColumn() throws Exception {
        boot();
        String fresh = attackTable();
        resetSchema();

        asItWasBeforeV13();
        insertHit("10000000-0000-4000-8000-000000000001", "`lawful`", "0");
        insertHit("10000000-0000-4000-8000-000000000002", "`lawful`", "1");
        insertHit("10000000-0000-4000-8000-000000000003", "`lawful`", "NULL");
        migrate();

        Assertions.assertThat(attackTable()).isEqualTo(fresh);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT IFNULL(`lawfulness`, 'NULL') FROM `Attack` ORDER BY `uniqueIdentifier`"))
                    .containsExactly("CRIME", "UNKNOWN", "NULL");
            Assertions.assertThat(column(connection, "SELECT MAX(`version`) FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "`"))
                    .containsExactly("14");
        }
    }

    @Test
    @DisplayName("run again where it already ran, it changes nothing")
    void aSecondRunDoesNothing() throws Exception {
        boot();
        insertHit("10000000-0000-4000-8000-000000000001", "`lawfulness`", "'CONSENT'");
        String once = attackTable();

        try (Connection connection = connect()) {
            SqlScripts.run(connection, Modules.mainResource(V13));
            Assertions.assertThat(column(connection, "SELECT `lawfulness` FROM `Attack`")).containsExactly("CONSENT");
        }

        Assertions.assertThat(attackTable()).isEqualTo(once);
    }

    @Test
    @DisplayName("run before the tables exist, as on a brand-new server, it does nothing and fails nothing")
    void aDatabaseWithNoTablesIsLeftAlone() throws Exception {
        try (Connection connection = connect()) {
            Assertions.assertThatCode(() -> SqlScripts.run(connection, Modules.mainResource(V13))).doesNotThrowAnyException();
            Assertions.assertThat(column(connection,
                    "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack'")).isEmpty();
        }
    }

    @Test
    @DisplayName("the shipped rollback gives the yes or no back: a crime is no, every reason is yes")
    void theUndoPutsTheBooleanBack() throws Exception {
        boot();
        insertHit("10000000-0000-4000-8000-000000000001", "`lawfulness`", "'CRIME'");
        insertHit("10000000-0000-4000-8000-000000000002", "`lawfulness`", "'CONSENT'");
        insertHit("10000000-0000-4000-8000-000000000003", "`lawfulness`", "NULL");
        try (Connection connection = connect()) {
            // The script an operator runs: it goes back past V10 as well, so the hits are read under
            // their old names.
            SqlScripts.run(connection, ROLLBACK);
            Assertions.assertThat(column(connection, "SELECT IFNULL(`lawful`, 'NULL') FROM `attacks` ORDER BY `unique_identifier`"))
                    .containsExactly("0", "1", "NULL");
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

    /** The tables as a server that has run V1 to V12 has them: the yes or no, and 13 not recorded. */
    private static void asItWasBeforeV13() throws Exception {
        boot();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            UndoV14.run(statement);
            UndoV13.run(statement);
            statement.execute("DELETE FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "` WHERE `version` >= 13");
        }
    }

    /** One hit on BOB that answers, with the value given in the column given; the case is made once. */
    private static void insertHit(String id, String column, String value) throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT IGNORE INTO `Investigation` (`titlePlainText`, `status`, `createdAtEpochMs`,"
                    + " `investigationType`, `investigationUniqueIdentifier`)"
                    + " VALUES ('A case', 'OPEN', 1700000000123, 'MURDER', '" + CASE_ID + "')");
            statement.execute("INSERT INTO `Attack` (`uniqueIdentifier`, `investigationUuid`, `damageType`, `timestampEpochMs`,"
                    + " `victimUuid`, `world`, `attackXLocation`, `attackYLocation`, `attackZLocation`, `wasHit`, `damage`,"
                    + " `wasLethal`, `damagerEntityType`, `answeringVictimUuid`, " + column + ") VALUES ('" + id + "', '" + CASE_ID
                    + "', 'ENTITY', 1700000001000, '" + BOB + "', 'aaaaaaaa-0000-4000-8000-00000000000a', 1.5, 64.0, -2.5, 1, 3.0, 0,"
                    + " 'ZOMBIE', '" + BOB + "', " + value + ")");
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
