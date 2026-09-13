package net.democracycraft.homelandSecurity.internal.data.config;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code config.yml}: the database, the names shown when a player cannot be
 * resolved, and how much the plugin logs.
 * <p>
 * Read before anything else at boot, because the log level decides what the rest of the boot
 * prints, and read again on {@code /hs reload}. The database credentials go to DemocracyLib's
 * {@code MySQLManager.create} from here rather than it reading the file through Bukkit's config
 * API, so every file the plugin ships is read the same way.
 *
 * @param mysql   where the database is
 * @param display names shown in place of a player that cannot be resolved
 * @param logging how much of the plugin's own logging reaches the console
 */
@ConfigSerializable
public record PluginSettings(
        @Setting("mysql") MysqlSettings mysql,
        @Setting("display") DisplaySettings display,
        @Setting("logging") LoggingSettings logging
) {

    /** What boot runs on when config.yml cannot be read at all: the values it ships with. */
    public static final PluginSettings SHIPPED_FALLBACK = new PluginSettings(null, null, null);

    public PluginSettings {
        if (mysql == null) {
            mysql = new MysqlSettings(true, null, 0, null, null, null, false);
        }
        if (display == null) {
            display = new DisplaySettings(null, null);
        }
        if (logging == null) {
            logging = new LoggingSettings(null);
        }
    }

    /**
     * The {@code mysql} section. The blanks read as the same defaults the plugin used before this
     * file was typed, so a file that predates a key still connects to the same database.
     */
    @ConfigSerializable
    public record MysqlSettings(
            @Setting("enabled") boolean enabled,
            @Setting("host") String host,
            @Setting("port") int port,
            @Setting("database") String database,
            @Setting("user") String user,
            @Setting("password") String password,
            @Setting("useSSL") boolean useSsl
    ) {
        public MysqlSettings {
            if (host == null || host.isBlank()) {
                host = "localhost";
            }
            if (port <= 0) {
                port = 3306;
            }
            if (database == null || database.isBlank()) {
                database = "homeland_security";
            }
            if (user == null) {
                user = "root";
            }
            if (password == null) {
                password = "";
            }
        }
    }

    /** The {@code display} section; a blank keeps the built-in text. */
    @ConfigSerializable
    public record DisplaySettings(
            @Setting("unknown-player-name") @Nullable String unknownPlayerName,
            @Setting("no-players-text") @Nullable String noPlayersText
    ) {
    }

    /** The {@code logging} section; a blank or unknown level logs at info. */
    @ConfigSerializable
    public record LoggingSettings(
            @Setting("level") @Nullable String level
    ) {
    }
}
