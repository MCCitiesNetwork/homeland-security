package com.minecraftcitiesnetwork.homelandsecurity.database;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.SqlScripts;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * V10 renames every table and column, on a database that holds every case the server has had.
 * <p>
 * What it has to prove is that a migrated database is the database a new server gets: the same
 * columns, types, keys, indexes and foreign keys, under the same names. So each test builds the
 * tables as they were before V10, migrates, and compares what {@code information_schema} says with
 * a database made from nothing. There are two starting points, each a {@link Start}: the shipped DDL
 * at version 9 ({@code schema/tables-before-v10.sql}), and the tables of the production database
 * as they were dumped ({@code schema/tables-production-before-v10.sql}).
 * <p>
 * The way back, {@code docs/database/V10-rollback.sql}, is held the same way against the old tables. The
 * script undoes V12, then allows V11's five columns to be NULL again, before it renames anything.
 */
@Testcontainers
class SchemaRenameIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final Logger LOGGER = Loggers.quiet(SchemaRenameIT.class.getName());
    private static final Path ROLLBACK = Modules.root().resolve("docs/database/V10-rollback.sql");

    /** A database V10 starts from. */
    enum Start {
        /** What the code made at version 9, with the version table the test adds. */
        SHIPPED(SqlScripts.TABLES_BEFORE_V10, true),
        /** What production holds, version table included. */
        PRODUCTION(SqlScripts.TABLES_PRODUCTION_BEFORE_V10, false);

        private final Path script;
        private final boolean addsVersionTable;

        Start(Path script, boolean addsVersionTable) {
            this.script = script;
            this.addsVersionTable = addsVersionTable;
        }
    }

    private static final String CASE_ID = "11111111-2222-3333-4444-555555555555";
    private static final String FIGHT_ID = "66666666-7777-8888-9999-aaaaaaaaaaaa";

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

    @ParameterizedTest
    @EnumSource(Start.class)
    @DisplayName("a migrated database has the schema a new server gets")
    void aMigratedDatabaseMatchesANewOne(Start start) throws Exception {
        boot();
        List<String> fresh = shape();
        resetSchema();

        asItWas(start);
        boot();

        Assertions.assertThat(shape()).containsExactlyElementsOf(fresh);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT `version` FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "` ORDER BY `version`"))
                    .as("every step's version is recorded")
                    .containsExactlyElementsOf(HomelandSecuritySchemaMigrator.STEPS.stream()
                            .map(step -> String.valueOf(step.version())).toList());
            Assertions.assertThat(column(connection, "SELECT TABLE_NAME FROM information_schema.TABLES"
                    + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'schema_version'"))
                    .as("the bare version table is gone").isEmpty();
        }
    }

    /**
     * Run from both starts on purpose: production's own tables declare their foreign keys with
     * {@code ON DELETE CASCADE} themselves, so the cascade checked below is proved on those as well as
     * on the shipped ones.
     */
    @ParameterizedTest
    @EnumSource(Start.class)
    @DisplayName("the rows are still there, under the new names")
    void theRowsAreKept(Start start) throws Exception {
        asItWas(start);
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO `investigations` (`title_plain_text`, `status`, `created_at_epoch_ms`,"
                    + " `investigation_type`, `investigation_unique_identifier`)"
                    + " VALUES ('A case', 'OPEN', 1700000000123, 'MURDER', '" + CASE_ID + "')");
            statement.execute("INSERT INTO `fights` (`investigation_uuid`, `fight_unique_identifier`,"
                    + " `fight_start_epoch_ms`, `fight_end_epoch_ms`)"
                    + " VALUES ('" + CASE_ID + "', '" + FIGHT_ID + "', 1700000000456, 1700000000789)");
        }

        boot();

        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT `createdAtEpochMs` FROM `Investigation`"
                    + " WHERE `investigationUniqueIdentifier` = '" + CASE_ID + "'")).containsExactly("1700000000123");
            Assertions.assertThat(column(connection, "SELECT `fightEndEpochMs` FROM `Fight`"
                    + " WHERE `investigationUuid` = '" + CASE_ID + "'")).containsExactly("1700000000789");
            // The foreign key followed both renames: deleting the case still takes its fight.
            try (Statement statement = connection.createStatement()) {
                statement.execute("DELETE FROM `Investigation`");
            }
            Assertions.assertThat(column(connection, "SELECT COUNT(*) FROM `Fight`")).containsExactly("0");
        }
    }

    @ParameterizedTest
    @EnumSource(Start.class)
    @DisplayName("a run that stopped halfway is finished by the next boot")
    void aHalfFinishedRunIsFinished(Start start) throws Exception {
        boot();
        List<String> fresh = shape();
        resetSchema();

        asItWas(start);
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            // DDL commits as it goes, so a crash leaves some tables done, one renamed with its
            // columns still to do, and the version still at nine.
            statement.execute("RENAME TABLE `investigations` TO `Investigation`");
            statement.execute("ALTER TABLE `Investigation`"
                    + " RENAME COLUMN `title_plain_text` TO `titlePlainText`,"
                    + " RENAME COLUMN `created_at_epoch_ms` TO `createdAtEpochMs`,"
                    + " RENAME COLUMN `investigation_type` TO `investigationType`,"
                    + " RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`");
            statement.execute("RENAME TABLE `fights` TO `Fight`");
        }
        boot();

        Assertions.assertThat(shape()).containsExactlyElementsOf(fresh);
    }

    @ParameterizedTest
    @EnumSource(Start.class)
    @DisplayName("the rollback script puts back the schema from before, and the old version table")
    void theRollbackPutsTheOldSchemaBack(Start start) throws Exception {
        asItWas(start);
        List<String> before = shape();

        boot();
        run(ROLLBACK);
        // The whole file twice, since somebody running it by hand may.
        run(ROLLBACK);

        Assertions.assertThat(shape()).containsExactlyElementsOf(before);
        try (Connection connection = connect()) {
            Assertions.assertThat(column(connection, "SELECT MAX(`version`) FROM `schema_version`")).containsExactly("9");
            Assertions.assertThat(column(connection, "SELECT TABLE_NAME FROM information_schema.TABLES"
                    + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME LIKE '%schema_version'"))
                    .as("the named version table is back under its old name, once")
                    .containsExactly("schema_version");
        }
    }

    /** Migrates and creates the tables, in the order the plugin's boot does. */
    private static void boot() throws Exception {
        try (HomelandDatabase database = TestDatabases.open(MARIADB)) {
            new HomelandSecuritySchemaMigrator().migrate(database.dataSource(), LOGGER);
            database.createTables().join();
        }
    }

    /** The tables under their old names, and the old version table saying nine steps have run. */
    private static void asItWas(Start start) throws Exception {
        run(start.script);
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            if (start.addsVersionTable) {
                statement.execute("""
                        CREATE TABLE `schema_version` (
                          `version` INT NOT NULL,
                          `description` VARCHAR(255) NOT NULL,
                          `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          PRIMARY KEY (`version`)
                        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            }
            for (int version = 1; version <= 9; version++) {
                statement.execute("INSERT INTO `schema_version` (`version`, `description`) VALUES (" + version + ", 'before')");
            }
        }
    }

    private static void run(Path script) throws Exception {
        try (Connection connection = connect()) {
            SqlScripts.run(connection, script);
        }
    }

    /**
     * Everything {@code information_schema} holds about the plugin's tables, one line per column,
     * index part and foreign key, in a fixed order. The version table is left out: it is the one
     * table whose name differs between the two schemas on purpose.
     */
    private static List<String> shape() throws Exception {
        List<String> shape = new ArrayList<>();
        try (Connection connection = connect()) {
            shape.addAll(column(connection, """
                    SELECT CONCAT_WS(' | ', 'column', TABLE_NAME, ORDINAL_POSITION, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE,
                                     IFNULL(COLUMN_DEFAULT, '-'), COLUMN_KEY, EXTRA, IFNULL(COLLATION_NAME, '-'))
                    FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME NOT LIKE '%schema_version'
                    ORDER BY BINARY TABLE_NAME, ORDINAL_POSITION"""));
            shape.addAll(column(connection, """
                    SELECT CONCAT_WS(' | ', 'index', TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX, COLUMN_NAME, NON_UNIQUE)
                    FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME NOT LIKE '%schema_version'
                    ORDER BY BINARY TABLE_NAME, BINARY INDEX_NAME, SEQ_IN_INDEX"""));
            shape.addAll(column(connection, """
                    SELECT CONCAT_WS(' | ', 'foreign key', k.TABLE_NAME, k.CONSTRAINT_NAME, k.COLUMN_NAME,
                                     k.REFERENCED_TABLE_NAME, k.REFERENCED_COLUMN_NAME, r.UPDATE_RULE, r.DELETE_RULE)
                    FROM information_schema.KEY_COLUMN_USAGE k
                    JOIN information_schema.REFERENTIAL_CONSTRAINTS r
                      ON r.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA AND r.CONSTRAINT_NAME = k.CONSTRAINT_NAME
                     AND r.TABLE_NAME = k.TABLE_NAME
                    WHERE k.TABLE_SCHEMA = DATABASE() AND k.REFERENCED_TABLE_NAME IS NOT NULL
                    ORDER BY BINARY k.TABLE_NAME, BINARY k.CONSTRAINT_NAME, k.ORDINAL_POSITION"""));
        }
        Assertions.assertThat(shape).as("the plugin's tables").hasSizeGreaterThan(250);
        return shape;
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
