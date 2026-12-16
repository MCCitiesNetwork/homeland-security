package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.database.DatabaseMappers;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.testcontainers.containers.MariaDBContainer;

import java.util.logging.Logger;

/**
 * The plugin's own database classes, pointed at a Testcontainers MariaDB. Every database test gets
 * its {@link HomelandDatabase} and its tables here.
 */
public final class TestDatabases {

    private TestDatabases() {
    }

    /** The production pool and every production mapper, against the container. Creates no table. */
    public static HomelandDatabase open(MariaDBContainer<?> mysql) {
        return new HomelandDatabase(settings(mysql), DatabaseMappers.ALL, logger());
    }

    /**
     * {@link #open} with every table created, the way the boot creates them: from the shipped
     * {@code schema/tables.sql}, through {@link HomelandDatabase#createTables}.
     */
    public static HomelandDatabase withTables(MariaDBContainer<?> mysql) {
        HomelandDatabase database = open(mysql);
        database.createTables().join();
        return database;
    }

    public static Logger logger() {
        return Loggers.quiet("HomelandSecurityTest");
    }

    private static PluginSettings.MysqlSettings settings(MariaDBContainer<?> mysql) {
        return new PluginSettings.MysqlSettings(true, mysql.getHost(), mysql.getFirstMappedPort(),
                mysql.getDatabaseName(), mysql.getUsername(), mysql.getPassword(), false);
    }
}
