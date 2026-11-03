package net.democracycraft.homelandSecurity.internal.util.database;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.SchemaMigrator;
import org.jetbrains.annotations.NotNull;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Applies ordered schema changes before the tables are created.
 * <p>
 * Until this existed, {@code CREATE TABLE IF NOT EXISTS} in {@link DatabaseBootstrap} was the whole
 * of the schema handling. That creates a table that is absent and does nothing at all to one that is
 * present, so a column added, renamed or retyped on a DAO interface reached a fresh database and
 * never reached production - and said nothing either way. The reads simply came back empty.
 * <p>
 * Steps run in version order inside a transaction, each one committed and recorded in
 * {@code schema_version} before the next begins, so a failure halfway leaves the database on the
 * last version that fully applied rather than somewhere in between.
 * <p>
 * Write every step so that running it twice is harmless and running it against a brand-new database
 * is harmless. Migration runs <em>before</em> table creation, so on a first boot the table a step
 * refers to does not exist yet. The MySQL idiom for that is to check {@code information_schema} and
 * prepare either the real statement or {@code DO 0}; see {@code V1__rename_attack_z_column.sql}.
 */
public final class HomelandSecuritySchemaMigrator extends SchemaMigrator {

    /** Resource folder inside the jar. Combined with each step's own path by the migrator. */
    private static final Path MIGRATIONS = Path.of("migrations");

    /**
     * Every schema change, in order. Append only, and never renumber: the version recorded against a
     * production database is what decides which of these still have to run.
     */
    public static final List<MigrationStep> STEPS = List.of(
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
                    "V7__add_player_corpse_skin.sql"));

    @Override
    protected String bootstrapDdl() {
        return """
                CREATE TABLE IF NOT EXISTS `schema_version` (
                  `version` INT NOT NULL,
                  `description` VARCHAR(255) NOT NULL,
                  `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (`version`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci""";
    }

    @Override
    protected String selectVersion() {
        // MAX over an empty table is one row holding NULL, which reads back as 0 - the version a
        // database that has never been migrated is on.
        return "SELECT MAX(`version`) FROM `schema_version`";
    }

    @Override
    protected String insertVersion() {
        return "INSERT INTO `schema_version` (`version`, `description`) VALUES (?, ?)";
    }

    /**
     * Brings the database up to the newest version in {@link #STEPS}.
     * <p>
     * Blocking, and meant to be: nothing may touch a table before its shape is settled.
     *
     * @param host     database host, from {@code mysql.host}
     * @param port     database port, from {@code mysql.port}
     * @param database schema name, from {@code mysql.database}
     * @param user     database user
     * @param password database password
     * @param useSsl   whether to negotiate SSL
     * @param logger   where each applied step is reported
     */
    public void migrate(
            @NotNull String host,
            int port,
            @NotNull String database,
            @NotNull String user,
            @NotNull String password,
            boolean useSsl,
            @NotNull Logger logger
    ) throws SQLException {
        String url = "jdbc:mysql://%s:%s/%s?useSSL=%s&autoReconnect=true&characterEncoding=UTF-8&serverTimezone=UTC"
                .formatted(host, port, database, String.valueOf(useSsl).toLowerCase(Locale.ROOT));

        // Its own connection, deliberately. SchemaMigrator closes what it is handed, and MySQLManager
        // holds a single shared connection for the whole plugin - closing that would take the
        // database out from under everything else.
        migrate(new DedicatedConnectionDataSource(url, user, password),
                MIGRATIONS,
                STEPS,
                HomelandSecuritySchemaMigrator.class.getClassLoader(),
                logger);
    }

    /** The smallest thing that satisfies the migrator: a fresh connection, closed when it is done. */
    private record DedicatedConnectionDataSource(String url, String user, String password) implements DataSource {

        @Override
        public Connection getConnection() throws SQLException {
            return DriverManager.getConnection(url, user, password);
        }

        @Override
        public Connection getConnection(String username, String secret) throws SQLException {
            return DriverManager.getConnection(url, username, secret);
        }

        @Override
        public PrintWriter getLogWriter() {
            return null;
        }

        @Override
        public void setLogWriter(PrintWriter out) {
            // Nothing to configure: this exists only to hand the migrator one connection.
        }

        @Override
        public void setLoginTimeout(int seconds) {
            // As above.
        }

        @Override
        public int getLoginTimeout() {
            return 0;
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            throw new SQLFeatureNotSupportedException();
        }

        @Override
        public <T> T unwrap(Class<T> type) throws SQLException {
            if (type.isInstance(this)) {
                return type.cast(this);
            }
            throw new SQLException("Not a wrapper for " + Objects.requireNonNull(type).getName());
        }

        @Override
        public boolean isWrapperFor(Class<?> type) {
            return type.isInstance(this);
        }
    }
}
