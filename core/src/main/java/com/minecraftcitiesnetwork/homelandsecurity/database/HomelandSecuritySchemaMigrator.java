package com.minecraftcitiesnetwork.homelandsecurity.database;

import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import java.sql.Connection;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.SchemaMigrator;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.OptionalInt;
import java.util.logging.Logger;

/**
 * Applies ordered schema changes before the tables are created.
 * <p>
 * Until this existed, {@code CREATE TABLE IF NOT EXISTS} in {@code schema/tables.sql} was the whole
 * of the schema handling. That creates a table that is absent and does nothing at all to one that is
 * present, so a column added, renamed or retyped reached a fresh database and never reached
 * production - and said nothing either way. The reads simply came back empty.
 * <p>
 * Steps run in version order inside a transaction, each one committed and recorded in
 * {@code homelandsecurity_schema_version} before the next begins, so a failure halfway leaves the database on the
 * last version that fully applied rather than somewhere in between.
 * <p>
 * Write every step so that running it twice is harmless and running it against a brand-new database
 * is harmless. Migration runs <em>before</em> table creation, so on a first boot the table a step
 * refers to does not exist yet. The MySQL idiom for that is to check {@code information_schema} and
 * prepare either the real statement or {@code DO 0}; see {@code V1__rename_attack_z_column.sql}.
 */
public final class HomelandSecuritySchemaMigrator extends SchemaMigrator {

    /** Resource folder inside the jar. Combined with each step's own path by the migrator. Tests read it too. */
    public static final @NotNull Path MIGRATIONS = Path.of("sql/migrations");

    /** Named for the plugin: two plugins sharing a database would read each other's version from a bare name. */
    public static final @NotNull String VERSION_TABLE = "homelandsecurity_schema_version";

    /** What the table was called before it carried the plugin's name. */
    private static final @NotNull String LEGACY_VERSION_TABLE = "schema_version";

    /**
     * Two of this plugin's tables under their names before V10. Every install that ever booted has
     * both, since each boot created every table. No other plugin would name a table
     * {@code murder-investigations}, with its hyphen, so together they say the bare version table is ours.
     */
    private static final @NotNull List<String> LEGACY_OWN_TABLES = List.of("investigations", "murder-investigations");

    /** The step that renamed every table: the steps before it name the old tables. */
    public static final int RENAME_VERSION = 10;

    /**
     * Every schema change, in order. Append only, and never renumber: the version recorded against a
     * production database is what decides which of these still have to run.
     */
    public static final @NotNull List<MigrationStep> STEPS = List.of(
            new MigrationStep(1, "Rename attacks.attack_<_location to attack_z_location",
                    "V1__rename_attack_z_column.sql"),
            new MigrationStep(2, "Fix murder-investigations.is_selfe_defense to is_self_defence",
                    "V2__rename_self_defence_column.sql"),
            new MigrationStep(3, "Key jail_inventory by the prisoner so nobody can hold two sets of belongings",
                    "V3__key_jail_inventory_by_prisoner.sql"),
            new MigrationStep(4, "Rename murder-investigations.is_selfe_defense on databases the broken V2 already passed",
                    "V4__fix_self_defence_column_again.sql"),
            new MigrationStep(5, "Give wanted charges their own sentence minutes and let a removal name its charge",
                    "V5__add_wanted_charge_time_and_removal.sql"),
            new MigrationStep(6, "Give wanted charges a fine",
                    "V6__add_wanted_charge_fine.sql"),
            new MigrationStep(7, "Keep the skin a player corpse died in",
                    "V7__add_player_corpse_skin.sql"),
            new MigrationStep(8, "Let a reviewer mark a void upheld",
                    "V8__add_void_review.sql"),
            new MigrationStep(9, "Keep the order hits were dealt in, and the rule a wanted point was judged by",
                    "V9__add_hit_order_and_judged_rule.sql"),
            new MigrationStep(10, "Name every table in PascalCase and every column in camelCase",
                    "V10__rename_tables_and_columns.sql"),
            new MigrationStep(11, "Refuse a NULL in the case type and in a scanner's position and world",
                    "V11__require_five_columns.sql"),
            new MigrationStep(12, "Record which life of each side a hit is of",
                    "V12__record_the_life_of_a_hit.sql"),
            new MigrationStep(13, "Keep why a hit was no crime: a duel, consent or the place",
                    "V13__store_why_a_hit_was_no_crime.sql"),
            new MigrationStep(14, "Keep the step-in grace on each wanted point",
                    "V14__keep_the_step_in_grace_on_a_point.sql"));

    @Override
    protected @NotNull String bootstrapDdl() {
        return """
                CREATE TABLE IF NOT EXISTS `%s` (
                  `version` INT NOT NULL,
                  `description` VARCHAR(255) NOT NULL,
                  `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (`version`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""".formatted(VERSION_TABLE);
    }

    @Override
    protected @NotNull String selectVersion() {
        // MAX over an empty table is one row holding NULL, which reads back as 0 - the version a
        // database that has never been migrated is on.
        return "SELECT MAX(`version`) FROM `" + VERSION_TABLE + "`";
    }

    @Override
    protected @NotNull String insertVersion() {
        return "INSERT INTO `" + VERSION_TABLE + "` (`version`, `description`) VALUES (?, ?)";
    }

    /**
     * Brings the database up to the newest version in {@link #STEPS}.
     * <p>
     * Blocking, and meant to be: nothing may touch a table before its shape is settled.
     * <p>
     * Takes one connection from the pool. The migrator closes it when it is done, which hands it
     * back to the pool, and restores its auto-commit first.
     *
     * @param dataSource the plugin's pool, {@link HomelandDatabase#dataSource()}
     * @param logger     where each applied step is reported
     */
    public void migrate(@NotNull DataSource dataSource, @NotNull Logger logger) throws SQLException {
        carryOverLegacyVersionTable(dataSource, logger);
        migrate(dataSource,
                MIGRATIONS,
                STEPS,
                HomelandSecuritySchemaMigrator.class.getClassLoader(),
                logger);
    }

    /**
     * Renames the version table of a database that recorded its version before the table carried
     * the plugin's name. Without it such a database would look brand new, and every step from the
     * first would run again against tables that already have their changes.
     * <p>
     * A rename, not a copy: the rows production wrote are the ones kept. Where both tables exist,
     * nothing is touched; the named one is in use and the bare one may be another plugin's. A bare
     * table is taken only beside this plugin's own tables from before V10, so another plugin's is left alone.
     * <p>
     * It is also taken only when its highest version is below {@link #RENAME_VERSION}: no jar of
     * ours with the bare name ever recorded more. A higher one, or a table with no readable version,
     * is another plugin's sharing the database with an install of ours older than the migrator.
     * Taken, it would cost that plugin its table and make every boot of ours refuse it as newer than
     * we know. What this cannot tell apart: another plugin's table at 9 or below, beside our old
     * tables, is still taken, as every earlier jar took it.
     */
    private static void carryOverLegacyVersionTable(@NotNull DataSource dataSource, @NotNull Logger logger) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            if (tableExists(connection, LEGACY_VERSION_TABLE) && !tableExists(connection, VERSION_TABLE)
                    && hasLegacyOwnTables(connection)) {
                OptionalInt highest = highestLegacyVersion(connection);
                if (highest.isEmpty() || highest.getAsInt() >= RENAME_VERSION) {
                    StyledLog.warn(logger, "Database", "Left " + LEGACY_VERSION_TABLE + " as it is and started "
                            + VERSION_TABLE + " afresh: its highest version, "
                            + (highest.isEmpty() ? "unreadable" : String.valueOf(highest.getAsInt()))
                            + ", is not one this plugin ever recorded there, so it belongs to another plugin.");
                    return;
                }
                try (Statement statement = connection.createStatement()) {
                    statement.execute("RENAME TABLE `" + LEGACY_VERSION_TABLE + "` TO `" + VERSION_TABLE + "`");
                }
                StyledLog.info(logger, "Database",
                        "Renamed " + LEGACY_VERSION_TABLE + " to " + VERSION_TABLE + ", keeping the recorded version.");
            }
        }
    }

    /** The bare table's highest version: empty when it has no column a version can be read from. */
    private static @NotNull OptionalInt highestLegacyVersion(@NotNull Connection connection) {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT MAX(`version`) FROM `" + LEGACY_VERSION_TABLE + "`")) {
            // MAX over no rows is NULL, which reads as 0: a table with nothing recorded.
            return rows.next() ? OptionalInt.of(rows.getInt(1)) : OptionalInt.empty();
        } catch (SQLException notOurs) {
            return OptionalInt.empty();
        }
    }

    private static boolean hasLegacyOwnTables(@NotNull Connection connection) throws SQLException {
        for (String table : LEGACY_OWN_TABLES) {
            if (!tableExists(connection, table)) {
                return false;
            }
        }
        return true;
    }

    private static boolean tableExists(@NotNull Connection connection, @NotNull String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?")) {
            statement.setString(1, table);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getInt(1) > 0;
            }
        }
    }
}
