package net.democracycraft.homelandSecurity.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandSecuritySchemaMigrator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Runs the migrations against a real MySQL.
 * <p>
 * They cannot be checked any other way. The statements use {@code information_schema}, {@code
 * PREPARE} and {@code ALTER TABLE ... CHANGE COLUMN}, none of which H2 or SQLite will accept, and a
 * migration that does not work is only discovered on the boot it breaks.
 * <p>
 * The cases that matter are the three states a migration meets: a brand-new database where the table
 * does not exist yet, because migrations run before the tables are created; production, carrying the
 * old column name; and a database that has already been migrated, because the same jar boots twice.
 * <p>
 * Skipped without Docker rather than failed, so the suite stays runnable on a machine that has none.
 */
@Testcontainers(disabledWithoutDocker = true)
class SchemaMigrationIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final Logger LOGGER = Logger.getLogger(SchemaMigrationIT.class.getName());

    @BeforeEach
    void resetSchema() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            for (String table : tableNames(connection)) {
                statement.execute("DROP TABLE IF EXISTS `" + table + "`");
            }
        }
    }

    private static Connection connect() throws Exception {
        return DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    private static void migrate() throws Exception {
        // Through the plugin's own pool, as the boot does: the migrator closes the connection it is
        // handed, which returns it to the pool.
        try (HomelandDatabase database = TestDatabases.open(MYSQL)) {
            new HomelandSecuritySchemaMigrator().migrate(database.dataSource(), LOGGER);
        }
    }

    private static List<String> tableNames(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()")) {
            while (rows.next()) {
                tables.add(rows.getString(1));
            }
        }
        return tables;
    }

    private static List<String> columnNames(Connection connection, String table) throws Exception {
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT COLUMN_NAME FROM information_schema.COLUMNS"
                             + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "'")) {
            while (rows.next()) {
                columns.add(rows.getString(1));
            }
        }
        return columns;
    }

    @Test
    @DisplayName("a brand-new database migrates without the tables existing")
    void aBrandNewDatabaseMigrates() {
        // The state a first boot is in. Migrations run before the tables are created, so
        // every step has to tolerate its table being absent - a bare ALTER would stop the plugin.
        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("the version is recorded so steps do not run twice")
    void theVersionIsRecorded() throws Exception {
        migrate();

        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT MAX(`version`) FROM `schema_version`")) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(
                    HomelandSecuritySchemaMigrator.STEPS.stream()
                            .mapToInt(step -> step.version())
                            .max()
                            .orElseThrow());
        }
    }

    @Test
    @DisplayName("migrating twice is harmless")
    void migratingTwiceIsHarmless() {
        assertThatCode(() -> {
            migrate();
            migrate();
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("V1 renames the attack z column where the old name is present")
    void v1RenamesTheAttackZColumn() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            // The production shape: the typo as the real column name.
            statement.execute("""
                    CREATE TABLE `attacks` (
                      `unique_identifier` VARCHAR(36) NOT NULL,
                      `attack_<_location` DOUBLE NOT NULL,
                      PRIMARY KEY (`unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `attacks` VALUES ('keep-me', -256.75)");
        }

        migrate();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "attacks"))
                    .contains("attack_z_location")
                    .doesNotContain("attack_<_location");

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `attack_z_location` FROM `attacks` WHERE `unique_identifier` = 'keep-me'")) {
                assertThat(rows.next()).as("renaming a column must not lose its rows").isTrue();
                assertThat(rows.getDouble(1)).isEqualTo(-256.75);
            }
        }
    }

    @Test
    @DisplayName("V2 renames the self-defence column on the real hyphenated table")
    void v2RenamesTheSelfDefenceColumn() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `murder-investigations` (
                      `investigation_unique_identifier` VARCHAR(36) NOT NULL,
                      `is_selfe_defense` BOOLEAN NOT NULL,
                      PRIMARY KEY (`investigation_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `murder-investigations` VALUES ('case-1', TRUE)");
        }

        migrate();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "murder-investigations"))
                    .contains("is_self_defence")
                    .doesNotContain("is_selfe_defense");

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `is_self_defence` FROM `murder-investigations` WHERE"
                                 + " `investigation_unique_identifier` = 'case-1'")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getBoolean(1)).isTrue();
            }
        }
    }

    @Test
    @DisplayName("V2 drops the typo column when a half-applied fix left both names present")
    void v2DropsTheTypoWhenBothColumnsPresent() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `murder-investigations` (
                      `investigation_unique_identifier` VARCHAR(36) NOT NULL,
                      `is_selfe_defense` BOOLEAN NOT NULL,
                      `is_self_defence` BOOLEAN NOT NULL,
                      PRIMARY KEY (`investigation_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `murder-investigations` VALUES ('case-1', TRUE, FALSE)");
        }

        migrate();

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            assertThat(columnNames(connection, "murder-investigations"))
                    .contains("is_self_defence")
                    .doesNotContain("is_selfe_defense");

            // An insert that names only the real column must now succeed - the leftover NOT NULL
            // typo column with no default is gone.
            statement.execute("INSERT INTO `murder-investigations` (`investigation_unique_identifier`, `is_self_defence`)"
                    + " VALUES ('case-2', TRUE)");
        }
    }

    private static List<String> primaryKeyColumns(Connection connection, String table) throws Exception {
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT COLUMN_NAME FROM information_schema.STATISTICS"
                             + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "'"
                             + " AND INDEX_NAME = 'PRIMARY' ORDER BY SEQ_IN_INDEX")) {
            while (rows.next()) {
                columns.add(rows.getString(1));
            }
        }
        return columns;
    }

    /** The shape production carried: keyed by the jailing, with a secondary index on the prisoner. */
    private static void createJailInventoryKeyedByJailing(Statement statement) throws Exception {
        statement.execute("""
                CREATE TABLE `jail_inventory` (
                  `jail_change_uuid` VARCHAR(36) NOT NULL,
                  `player_unique_identifier` VARCHAR(36) NOT NULL,
                  `status` VARCHAR(24) NOT NULL,
                  `storage_bytes` MEDIUMBLOB,
                  `armor_bytes` MEDIUMBLOB,
                  `off_hand_bytes` MEDIUMBLOB,
                  `confiscated_at_epoch_ms` BIGINT,
                  `released_at_epoch_ms` BIGINT,
                  PRIMARY KEY (`jail_change_uuid`),
                  KEY `idx_jail_inventory_player_unique_identifier` (`player_unique_identifier`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
    }

    @Test
    @DisplayName("V3 keys jail_inventory by the prisoner, parking the duplicate rather than dropping it")
    void v3KeysJailInventoryByThePrisoner() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createJailInventoryKeyedByJailing(statement);
            // One prisoner with two sets of belongings: the state that let a release destroy one of
            // them. The earlier confiscation is the one they were booked in with.
            statement.execute("INSERT INTO `jail_inventory` (`jail_change_uuid`, `player_unique_identifier`,"
                    + " `status`, `confiscated_at_epoch_ms`) VALUES"
                    + " ('jailing-1', 'escapee', 'HELD', 1000),"
                    + " ('jailing-2', 'escapee', 'HELD', 2000),"
                    + " ('jailing-3', 'someone-else', 'HELD', 1500)");
        }

        migrate();

        try (Connection connection = connect()) {
            assertThat(primaryKeyColumns(connection, "jail_inventory"))
                    .as("a second set of belongings must be impossible, not merely unlikely")
                    .containsExactly("player_unique_identifier");

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `jail_change_uuid` FROM `jail_inventory` ORDER BY `jail_change_uuid`")) {
                List<String> kept = new ArrayList<>();
                while (rows.next()) {
                    kept.add(rows.getString(1));
                }
                assertThat(kept).containsExactly("jailing-1", "jailing-3");
            }

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `jail_change_uuid`, `player_unique_identifier` FROM `jail_inventory_orphaned`")) {
                assertThat(rows.next())
                        .as("belongings that lose the key are somebody's items and must be kept")
                        .isTrue();
                assertThat(rows.getString(1)).isEqualTo("jailing-2");
                assertThat(rows.getString(2)).isEqualTo("escapee");
                assertThat(rows.next()).isFalse();
            }
        }
    }

    @Test
    @DisplayName("V3 leaves a jail_inventory already keyed by the prisoner alone")
    void v3LeavesAnAlreadyKeyedJailInventoryAlone() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `jail_inventory` (
                      `jail_change_uuid` VARCHAR(36) NOT NULL,
                      `player_unique_identifier` VARCHAR(36) NOT NULL,
                      `status` VARCHAR(24) NOT NULL,
                      PRIMARY KEY (`player_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `jail_inventory` VALUES ('jailing-1', 'prisoner', 'HELD')");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM `jail_inventory`")) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("V4 reaches a database the broken V2 already passed")
    void v4FixesADatabaseThatAlreadyRecordedVersionTwo() throws Exception {
        // Production's actual state. The broken V2 named murder_investigations, the table is
        // murder-investigations, so it matched nothing - but its statements ran, so version 2 was
        // recorded and committed. Correcting V2 in place cannot reach this database: the migrator
        // skips every step at or below the recorded version.
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `murder-investigations` (
                      `investigation_unique_identifier` VARCHAR(36) NOT NULL,
                      `is_selfe_defense` BOOLEAN NOT NULL,
                      PRIMARY KEY (`investigation_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `murder-investigations` VALUES ('case-1', TRUE)");

            statement.execute("""
                    CREATE TABLE `schema_version` (
                      `version` INT NOT NULL,
                      `description` VARCHAR(255) NOT NULL,
                      `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      PRIMARY KEY (`version`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `schema_version` (`version`, `description`) VALUES "
                    + "(1, 'attack z'), (2, 'self defence - ran, matched nothing')");
        }

        migrate();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "murder-investigations"))
                    .as("without a new version the typo would still be here, because V2 is behind us")
                    .contains("is_self_defence")
                    .doesNotContain("is_selfe_defense");

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `is_self_defence` FROM `murder-investigations` WHERE"
                                 + " `investigation_unique_identifier` = 'case-1'")) {
                assertThat(rows.next()).as("renaming a column must not lose its rows").isTrue();
                assertThat(rows.getBoolean(1)).isTrue();
            }
        }
    }

    @Test
    @DisplayName("V4 repairs a database carrying both column names, which is what stops saving")
    void v4RepairsADatabaseCarryingBothNames() throws Exception {
        // The state that takes a live server down. Somebody hand-ran ADD COLUMN `is_self_defence`
        // so reads would work, which left the typo column beside it - NOT NULL, no default. The DAO
        // writes only the correct name, so every insert fails with "Field 'is_selfe_defense'
        // doesn't have a default value" and no murder case can be saved at all.
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `murder-investigations` (
                      `investigation_unique_identifier` VARCHAR(36) NOT NULL,
                      `is_selfe_defense` BOOLEAN NOT NULL,
                      `is_self_defence` BOOLEAN NOT NULL DEFAULT FALSE,
                      PRIMARY KEY (`investigation_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            // The real verdict is in the typo column; the hand-added one defaulted to false.
            statement.execute("INSERT INTO `murder-investigations` VALUES ('case-1', TRUE, FALSE)");

            statement.execute("""
                    CREATE TABLE `schema_version` (
                      `version` INT NOT NULL,
                      `description` VARCHAR(255) NOT NULL,
                      `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      PRIMARY KEY (`version`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `schema_version` (`version`, `description`) VALUES "
                    + "(1, 'attack z'), (2, 'self defence - ran, matched nothing')");
        }

        migrate();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "murder-investigations"))
                    .doesNotContain("is_selfe_defense");

            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(
                         "SELECT `is_self_defence` FROM `murder-investigations` WHERE"
                                 + " `investigation_unique_identifier` = 'case-1'")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getBoolean(1))
                        .as("the verdict lived in the typo column and has to survive the drop")
                        .isTrue();
            }

            try (Statement statement = connection.createStatement()) {
                assertThatCode(() -> statement.execute(
                        "INSERT INTO `murder-investigations` (`investigation_unique_identifier`,"
                                + " `is_self_defence`) VALUES ('case-2', FALSE)"))
                        .as("this is the insert the DAO makes, and the outage was it failing")
                        .doesNotThrowAnyException();
            }
        }
    }

    @Test
    @DisplayName("V4 is a no-op on a database that is already correct")
    void v4DoesNothingWhenTheColumnIsAlreadyRight() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `murder-investigations` (
                      `investigation_unique_identifier` VARCHAR(36) NOT NULL,
                      `is_self_defence` BOOLEAN NOT NULL,
                      PRIMARY KEY (`investigation_unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
            statement.execute("INSERT INTO `murder-investigations` VALUES ('case-1', TRUE)");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "murder-investigations")).contains("is_self_defence");
        }
    }

    @Test
    @DisplayName("a table already carrying the new name is left alone")
    void anAlreadyMigratedTableIsLeftAlone() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE `attacks` (
                      `unique_identifier` VARCHAR(36) NOT NULL,
                      `attack_z_location` DOUBLE NOT NULL,
                      PRIMARY KEY (`unique_identifier`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "attacks")).contains("attack_z_location");
        }
    }

    private static void createWantedHistoryWithoutChargeTime(Statement statement) throws Exception {
        // The table as production has it before V5.
        statement.execute("""
                CREATE TABLE `wanted_level_history` (
                  `change_uuid` VARCHAR(36) NOT NULL,
                  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
                  `changed_at_epoch_ms` BIGINT NOT NULL,
                  `previous_wanted_level` INT NOT NULL,
                  `new_wanted_level` INT NOT NULL,
                  `actor_identifier` VARCHAR(255),
                  `reason` TEXT,
                  `investigation_unique_identifier` VARCHAR(36),
                  `metadata` TEXT,
                  PRIMARY KEY (`change_uuid`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
    }

    @Test
    @DisplayName("V5 gives an existing wanted history its charge time and removal columns, empty")
    void v5AddsChargeTimeAndRemovalColumns() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createWantedHistoryWithoutChargeTime(statement);
            statement.execute("INSERT INTO `wanted_level_history` VALUES"
                    + " ('change-1', 'criminal-1', 1712345678000, 0, 2, 'system:case-solved', 'Murder of Steve', NULL, NULL)");
        }

        migrate();

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            assertThat(columnNames(connection, "wanted_level_history"))
                    .contains("sentence_minutes", "removes_change_uuid");

            try (ResultSet rows = statement.executeQuery(
                    "SELECT `new_wanted_level`, `sentence_minutes`, `removes_change_uuid` FROM `wanted_level_history`")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).as("the existing row survives").isEqualTo(2);
                rows.getInt(2);
                assertThat(rows.wasNull())
                        .as("an existing charge has no time of its own, so it keeps the rate it was always priced at")
                        .isTrue();
                assertThat(rows.getString(3)).isNull();
            }
        }
    }

    @Test
    @DisplayName("V5 leaves a wanted history that already has the columns alone")
    void v5DoesNothingWhenTheColumnsAreThere() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createWantedHistoryWithoutChargeTime(statement);
            statement.execute("ALTER TABLE `wanted_level_history` ADD COLUMN `sentence_minutes` INT NULL");
            statement.execute("ALTER TABLE `wanted_level_history` ADD COLUMN `removes_change_uuid` VARCHAR(36) NULL");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "wanted_level_history"))
                    .contains("sentence_minutes", "removes_change_uuid");
        }
    }

    @Test
    @DisplayName("V6 gives an existing wanted history its fine column, empty, so no old charge is ever billed")
    void v6AddsTheFineColumn() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createWantedHistoryWithoutChargeTime(statement);
            statement.execute("INSERT INTO `wanted_level_history` VALUES"
                    + " ('change-1', 'criminal-1', 1712345678000, 0, 2, 'system:case-solved', 'Murder of Steve', NULL, NULL)");
        }

        migrate();

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            assertThat(columnNames(connection, "wanted_level_history")).contains("fine_cents");

            try (ResultSet rows = statement.executeQuery(
                    "SELECT `new_wanted_level`, `fine_cents` FROM `wanted_level_history`")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).as("the existing row survives").isEqualTo(2);
                rows.getLong(2);
                assertThat(rows.wasNull())
                        .as("a charge filed before fines existed has none, and is never billed after the fact")
                        .isTrue();
            }
        }
    }

    @Test
    @DisplayName("V6 leaves a wanted history that already has the fine column alone")
    void v6DoesNothingWhenTheColumnIsThere() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createWantedHistoryWithoutChargeTime(statement);
            statement.execute("ALTER TABLE `wanted_level_history` ADD COLUMN `fine_cents` BIGINT NULL");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "wanted_level_history")).contains("fine_cents");
        }
    }

    private static void createRecordVoidsWithoutReview(Statement statement) throws Exception {
        // The table as production has it before V8.
        statement.execute("""
                CREATE TABLE `record_voids` (
                  `void_uuid` VARCHAR(36) NOT NULL,
                  `void_kind` VARCHAR(16) NOT NULL,
                  `investigation_unique_identifier` VARCHAR(36),
                  `voided_at_epoch_ms` BIGINT NOT NULL,
                  `voided_by_unique_identifier` VARCHAR(36) NOT NULL,
                  `reason` TEXT NOT NULL,
                  `records_erased` BOOLEAN NOT NULL,
                  `jailings_erased` INT NOT NULL,
                  `players_released` INT NOT NULL,
                  `fine_cents_cancelled` BIGINT NOT NULL,
                  PRIMARY KEY (`void_uuid`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""");
    }

    @Test
    @DisplayName("V8 gives existing voids their review columns, empty, so every one is left to review")
    void v8AddsTheReviewColumns() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createRecordVoidsWithoutReview(statement);
            statement.execute("INSERT INTO `record_voids` VALUES"
                    + " ('void-1', 'CASE', NULL, 1712345678000, 'dhs-1', 'Bystanders', TRUE, 2, 1, 4200)");
        }

        migrate();

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            assertThat(columnNames(connection, "record_voids"))
                    .contains("reviewed_at_epoch_ms", "reviewed_by_unique_identifier");

            try (ResultSet rows = statement.executeQuery(
                    "SELECT `reason`, `reviewed_at_epoch_ms`, `reviewed_by_unique_identifier` FROM `record_voids`")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).as("the existing row survives").isEqualTo("Bystanders");
                rows.getLong(2);
                assertThat(rows.wasNull()).as("an existing void has not been reviewed").isTrue();
                assertThat(rows.getString(3)).isNull();
            }
        }
    }

    @Test
    @DisplayName("V8 runs on a database with no record_voids table")
    void v8RunsWithoutTheTable() throws Exception {
        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(tableNames(connection)).doesNotContain("record_voids");
        }
    }

    @Test
    @DisplayName("V8 leaves voids that already have the review columns alone")
    void v8DoesNothingWhenTheColumnsAreThere() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            createRecordVoidsWithoutReview(statement);
            statement.execute("ALTER TABLE `record_voids` ADD COLUMN `reviewed_at_epoch_ms` BIGINT NULL,"
                    + " ADD COLUMN `reviewed_by_unique_identifier` VARCHAR(36) NULL");
        }

        assertThatCode(SchemaMigrationIT::migrate).doesNotThrowAnyException();

        try (Connection connection = connect()) {
            assertThat(columnNames(connection, "record_voids"))
                    .contains("reviewed_at_epoch_ms", "reviewed_by_unique_identifier");
        }
    }
}
