package com.minecraftcitiesnetwork.homelandsecurity.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.SqlScripts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV12;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV13;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.UndoV14;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * V11 makes five columns {@code NOT NULL}: the case type and a scanner's three coordinates and world.
 * <p>
 * It must change them on a database from before it, leave a new one and a migrated one alone, and
 * refuse to run, changing nothing, when a row holds a NULL. Each test builds the tables as a fresh
 * server does, then puts the five columns back to nullable and takes version 11 out of the version
 * table: the state of a database that has run V1 to V10.
 */
@Testcontainers
class SchemaRequiredColumnsIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final Logger LOGGER = Loggers.quiet(SchemaRequiredColumnsIT.class.getName());

    private static final String LAST_VERSION = String.valueOf(HomelandSecuritySchemaMigrator.STEPS.stream()
            .mapToInt(MigrationStep::version).max().orElseThrow());
    private static final String CASE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String SCANNER_ID = "66666666-7777-8888-9999-aaaaaaaaaaaa";
    private static final String WORLD_ID = "bbbbbbbb-cccc-dddd-eeee-ffffffffffff";

    /** MariaDB's error for a NULL into a NOT NULL column (ER_BAD_NULL_ERROR). */
    static final int NULL_REFUSED = 1048;

    private static final String INVESTIGATION = "Investigation";
    private static final String SCANNER = "InvestigationScannerLocation";
    private static final List<String> COLUMNS = List.of(
            INVESTIGATION + ".investigationType", SCANNER + ".xCoordinate", SCANNER + ".yCoordinate",
            SCANNER + ".zCoordinate", SCANNER + ".worldUniqueIdentifier");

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
    @DisplayName("a database from before V11 ends with the five columns NOT NULL and its rows unchanged, as a new one is")
    void theColumnsBecomeRequired() throws Exception {
        boot();
        List<String> fresh = definitions();
        resetSchema();

        asItWasBeforeV11();
        insertCleanRows();
        migrate();

        Assertions.assertThat(definitions()).containsExactlyElementsOf(fresh);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT IS_NULLABLE FROM information_schema.COLUMNS"
                    + " WHERE TABLE_SCHEMA = DATABASE() AND CONCAT(TABLE_NAME, '.', COLUMN_NAME) IN ("
                    + String.join(", ", COLUMNS.stream().map(name -> "'" + name + "'").toList()) + ")"))
                    .containsOnly("NO").hasSize(5);
            Assertions.assertThat(column(connection, "SELECT CONCAT_WS('|', xCoordinate, yCoordinate, zCoordinate, worldUniqueIdentifier)"
                    + " FROM `" + SCANNER + "`")).containsExactly("10|64|-20|" + WORLD_ID);
            Assertions.assertThat(column(connection, "SELECT investigationType FROM `" + INVESTIGATION + "`")).containsExactly("MURDER");
            Assertions.assertThat(column(connection, "SELECT MAX(`version`) FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "`"))
                    .containsExactly(LAST_VERSION);
        }
    }

    @Test
    @DisplayName("a second run changes nothing")
    void aSecondRunDoesNothing() throws Exception {
        asItWasBeforeV11();
        insertCleanRows();
        migrate();
        List<String> once = definitions();

        migrate();

        Assertions.assertThat(definitions()).containsExactlyElementsOf(once);
        // The step is skipped by its version, so the statements are also run by hand against columns
        // that are already required: they must do nothing there either.
        try (Connection connection = connect()) {
            SqlScripts.run(connection, Modules.mainResource("sql/migrations/V11__require_five_columns.sql"));
        }
        Assertions.assertThat(definitions()).containsExactlyElementsOf(once);
    }

    @Test
    @DisplayName("a brand-new database passes, and records V11 and the steps after it")
    void aBrandNewDatabasePasses() throws Exception {
        Assertions.assertThatCode(SchemaRequiredColumnsIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT MAX(`version`) FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "`"))
                    .containsExactly(LAST_VERSION);
        }
    }

    @ParameterizedTest(name = "a NULL in {0} stops the step, names the column, and changes nothing")
    @ValueSource(strings = {"Investigation.investigationType", "InvestigationScannerLocation.xCoordinate",
            "InvestigationScannerLocation.yCoordinate", "InvestigationScannerLocation.zCoordinate",
            "InvestigationScannerLocation.worldUniqueIdentifier"})
    void aNullStopsTheStep(String column) throws Exception {
        asItWasBeforeV11();
        insertCleanRows();
        String table = column.substring(0, column.indexOf('.'));
        String name = column.substring(column.indexOf('.') + 1);
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("UPDATE `" + table + "` SET `" + name + "` = NULL");
        }
        List<String> before = definitions();

        // Not strict, server-wide: the migrator opens a connection of its own, which a session
        // setting here would not reach, and it is the one MariaDB would let turn the NULL into a value.
        String strict = globalSqlMode();
        setGlobalSqlMode("");
        try {
            Assertions.assertThatThrownBy(SchemaRequiredColumnsIT::migrate)
                    .hasStackTraceContaining(column)
                    .hasStackTraceContaining("docs/database/V11.md");
        } finally {
            setGlobalSqlMode(strict);
        }

        Assertions.assertThat(definitions()).as("every column is as it was, the four that could have been changed too")
                .containsExactlyElementsOf(before);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT COUNT(*) FROM `" + table + "` WHERE `" + name + "` IS NULL"))
                    .as("the row is still there, with its NULL").containsExactly("1");
            Assertions.assertThat(column(connection, "SELECT COUNT(*) FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE
                    + "` WHERE `version` = 11")).as("V11 is not recorded").containsExactly("0");
        }
    }

    @ParameterizedTest(name = "after V11 an insert of NULL into {0} is refused")
    @ValueSource(strings = {"Investigation.investigationType", "InvestigationScannerLocation.xCoordinate",
            "InvestigationScannerLocation.yCoordinate", "InvestigationScannerLocation.zCoordinate",
            "InvestigationScannerLocation.worldUniqueIdentifier"})
    void aNullIsRefusedAfterwards(String column) throws Exception {
        asItWasBeforeV11();
        migrate();
        String table = column.substring(0, column.indexOf('.'));
        String name = column.substring(column.indexOf('.') + 1);
        String columns = table.equals(INVESTIGATION)
                ? "`titlePlainText`, `status`, `createdAtEpochMs`, `investigationType`, `investigationUniqueIdentifier`"
                : "`uniqueIdentifier`, `xCoordinate`, `yCoordinate`, `zCoordinate`, `worldUniqueIdentifier`";
        String values = table.equals(INVESTIGATION)
                ? "'A case', 'OPEN', 1700000000123, " + (name.equals("investigationType") ? "NULL" : "'MURDER'") + ", '" + CASE_ID + "'"
                : "'" + SCANNER_ID + "', " + scannerValue(name, "xCoordinate", "10") + ", " + scannerValue(name, "yCoordinate", "64")
                        + ", " + scannerValue(name, "zCoordinate", "-20") + ", " + scannerValue(name, "worldUniqueIdentifier", "'" + WORLD_ID + "'");

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            Assertions.assertThatThrownBy(() -> statement.execute("INSERT INTO `" + table + "` (" + columns + ") VALUES (" + values + ")"))
                    .isInstanceOfSatisfying(SQLException.class, failure -> Assertions.assertThat(failure.getErrorCode())
                            .as("MariaDB's \"Column cannot be null\"").isEqualTo(NULL_REFUSED));
        }
    }

    private static String scannerValue(String nulled, String column, String value) {
        return nulled.equals(column) ? "NULL" : value;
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

    /**
     * The tables as a server that has run V1 to V10 has them: the five columns can be NULL, neither 11
     * nor any later step is recorded, and what a later step added is not there.
     */
    private static void asItWasBeforeV11() throws Exception {
        boot();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE `" + INVESTIGATION + "` MODIFY `investigationType` VARCHAR(36) NULL");
            statement.execute("ALTER TABLE `" + SCANNER + "` MODIFY `xCoordinate` INT NULL, MODIFY `yCoordinate` INT NULL,"
                    + " MODIFY `zCoordinate` INT NULL, MODIFY `worldUniqueIdentifier` VARCHAR(36) NULL");
            UndoV14.run(statement);
            UndoV13.run(statement);
            UndoV12.run(statement);
            statement.execute("DELETE FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "` WHERE `version` >= 11");
        }
    }

    private static void insertCleanRows() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO `" + INVESTIGATION + "` (`titlePlainText`, `status`, `createdAtEpochMs`,"
                    + " `investigationType`, `investigationUniqueIdentifier`)"
                    + " VALUES ('A case', 'OPEN', 1700000000123, 'MURDER', '" + CASE_ID + "')");
            statement.execute("INSERT INTO `" + SCANNER + "` (`uniqueIdentifier`, `xCoordinate`, `yCoordinate`, `zCoordinate`,"
                    + " `worldUniqueIdentifier`) VALUES ('" + SCANNER_ID + "', 10, 64, -20, '" + WORLD_ID + "')");
        }
    }

    /** What the server says each of the two tables is made of, which holds the type, null, character set and collation. */
    private static List<String> definitions() throws Exception {
        List<String> definitions = new ArrayList<>();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            for (String table : List.of(INVESTIGATION, SCANNER)) {
                try (ResultSet rows = statement.executeQuery("SHOW CREATE TABLE `" + table + "`")) {
                    rows.next();
                    definitions.add(rows.getString(2));
                }
            }
        }
        return definitions;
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

    private static String globalSqlMode() throws Exception {
        try (Connection connection = connectAsRoot()) {
            return column(connection, "SELECT @@GLOBAL.sql_mode").getFirst();
        }
    }

    private static void setGlobalSqlMode(String mode) throws Exception {
        try (Connection connection = connectAsRoot(); Statement statement = connection.createStatement()) {
            statement.execute("SET GLOBAL sql_mode = '" + mode + "'");
        }
    }

    /** The container's root, the account that may change a server-wide setting. */
    private static Connection connectAsRoot() throws Exception {
        return DriverManager.getConnection(MARIADB.getJdbcUrl(), "root", MARIADB.getPassword());
    }

    private static Connection connect() throws Exception {
        return DriverManager.getConnection(MARIADB.getJdbcUrl(), MARIADB.getUsername(), MARIADB.getPassword());
    }
}
