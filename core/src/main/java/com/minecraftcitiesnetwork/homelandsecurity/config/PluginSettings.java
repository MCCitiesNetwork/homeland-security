package com.minecraftcitiesnetwork.homelandsecurity.config;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.regex.Pattern;

/**
 * The settings in {@code config.yml}: the database, the names shown when a player cannot be
 * resolved, how much the plugin logs, and where the case audit writes its list.
 * <p>
 * Read before anything else at boot, because the log level decides what the rest of the boot
 * prints, and read again on {@code /hs reload}. The database credentials go to
 * {@code HomelandDatabase} from here rather than through Bukkit's config API, so every file the
 * plugin ships is read the same way.
 *
 * @param mysql   where the database is
 * @param display names shown in place of a player that cannot be resolved
 * @param logging how much of the plugin's own logging reaches the console
 * @param audit   where the case audit writes its list
 */
@ConfigSerializable
public record PluginSettings(
        @Setting("mysql") @Required @NotNull MysqlSettings mysql,
        @Setting("display") @Required @NotNull PlayerNameSettings display,
        @Setting("logging") @Required @NotNull LoggingSettings logging,
        @Setting("audit") @Required @NotNull AuditSettings audit
) {

    /** The values config.yml ships with, which a test holds to the shipped file. */
    private static final @NotNull String SHIPPED_HOST = "localhost";
    private static final int SHIPPED_PORT = 3306;
    private static final @NotNull String SHIPPED_DATABASE = "homeland_security";
    private static final @NotNull String SHIPPED_USER = "root";

    /** What boot runs on when config.yml cannot be read at all: the values it ships with. */
    public static final @NotNull PluginSettings SHIPPED_FALLBACK = new PluginSettings(
            new MysqlSettings(true, SHIPPED_HOST, SHIPPED_PORT, SHIPPED_DATABASE, SHIPPED_USER, "", false),
            new PlayerNameSettings("Unknown Player", "none", "Console", "Automatic"),
            new LoggingSettings(LoggingSettings.DEFAULT_LEVEL),
            new AuditSettings(AuditSettings.DEFAULT_REPORT_FILE));

    /**
     * The {@code mysql} section. A blank host, database or user reads as the shipped one, so a file
     * that predates a key still connects to the same database. A blank password stays blank.
     */
    @ConfigSerializable
    public record MysqlSettings(
            @Setting("enabled") boolean enabled,
            @Setting("host") @Required @NotNull String host,
            @Setting("port") int port,
            @Setting("database") @Required @NotNull String database,
            @Setting("user") @Required @NotNull String user,
            @Setting("password") @Required @NotNull String password,
            @Setting("useSSL") boolean useSsl
    ) {
        public MysqlSettings {
            if (host.isBlank()) {
                host = SHIPPED_HOST;
            }
            if (port <= 0) {
                port = SHIPPED_PORT;
            }
            if (database.isBlank()) {
                database = SHIPPED_DATABASE;
            }
            if (user.isBlank()) {
                user = SHIPPED_USER;
            }
        }
    }

    /** The {@code display} section; a blank holds the empty string, which {@code PlayerNames} reads as its built-in text. */
    @ConfigSerializable
    public record PlayerNameSettings(
            @Setting("unknown-player-name") @Required @NotNull String unknownPlayerName,
            @Setting("no-players-text") @Required @NotNull String noPlayersText,
            @Setting("console-name") @Required @NotNull String consoleName,
            @Setting("system-name") @Required @NotNull String systemName
    ) {
    }

    /** The {@code logging} section; a blank holds info, and so does an unknown level once it is applied. */
    @ConfigSerializable
    public record LoggingSettings(
            @Setting("level") @Required @NotNull String level
    ) {
        /** The level used when config.yml names none. */
        public static final @NotNull String DEFAULT_LEVEL = "info";

        public LoggingSettings {
            level = level.isBlank() ? DEFAULT_LEVEL : level;
        }
    }

    /**
     * The {@code audit} section; a blank keeps the built-in file name. A name that is not a plain
     * file name is refused when the file is read, and the built-in one written instead.
     */
    @ConfigSerializable
    public record AuditSettings(
            @Setting("report-file") @Required @NotNull String reportFile
    ) {
        /** The report's name when config.yml names none, or names one that is refused. */
        public static final @NotNull String DEFAULT_REPORT_FILE = "audit-report.tsv";

        private static final @NotNull Pattern PLAIN_FILE_NAME = Pattern.compile("[A-Za-z0-9]([A-Za-z0-9._-]*[A-Za-z0-9_-])?");
        private static final @NotNull Pattern WINDOWS_DEVICE =
                Pattern.compile("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?");

        public AuditSettings {
            if (reportFile.isBlank()) {
                reportFile = DEFAULT_REPORT_FILE;
            }
        }

        /**
         * Whether {@code report-file} is a plain file name, so the report stays in the plugin's
         * folder. Letters, digits, dots, dashes and underscores, starting with a letter or digit and
         * not ending in a dot. That leaves out every separator, a Windows drive or stream ({@code :}),
         * and {@code .} and {@code ..}, and it answers the same on every platform. A name Windows keeps
         * for a device, such as {@code NUL}, is refused as well.
         */
        public boolean reportFileIsPlain() {
            return PLAIN_FILE_NAME.matcher(reportFile).matches() && !WINDOWS_DEVICE.matcher(reportFile).matches();
        }

        /** The name the report is written under, in the plugin's folder. */
        public @NotNull String reportFileName() {
            return reportFileIsPlain() ? reportFile : DEFAULT_REPORT_FILE;
        }
    }
}
