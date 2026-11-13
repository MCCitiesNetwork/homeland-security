package net.democracycraft.homelandSecurity.fixtures;

import net.democracycraft.homelandSecurity.internal.data.config.PluginSettings;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseMappers;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.testcontainers.containers.MySQLContainer;

/**
 * The plugin's own database classes, pointed at a Testcontainers MySQL. Every database test gets
 * its {@link HomelandDatabase} and its tables here.
 */
public final class TestDatabases {

    private TestDatabases() {
    }

    /** The production pool and every production mapper, against the container. Creates no table. */
    public static HomelandDatabase open(MySQLContainer<?> mysql) {
        return new HomelandDatabase(settings(mysql), DatabaseMappers.ALL);
    }

    /**
     * {@link #open} with every table created, the way the boot creates them: from the shipped
     * {@code schema/tables.sql}, through {@link HomelandDatabase#createTables}.
     */
    public static HomelandDatabase withTables(MySQLContainer<?> mysql) {
        HomelandDatabase database = open(mysql);
        database.createTables(logger()).join();
        return database;
    }

    public static ComponentLogger logger() {
        return ComponentLogger.logger("HomelandSecurityTest");
    }

    private static PluginSettings.MysqlSettings settings(MySQLContainer<?> mysql) {
        return new PluginSettings.MysqlSettings(true, mysql.getHost(), mysql.getFirstMappedPort(),
                mysql.getDatabaseName(), mysql.getUsername(), mysql.getPassword(), false);
    }
}
