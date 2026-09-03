package net.democracycraft.homelandSecurity.internal.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Console logging on top of the {@link ComponentLogger}.
 * <p>
 * The point of logging components rather than strings is colouring each part of a line for what it
 * is, so a summary can be read at a glance instead of parsed. A single flat colour per line gets
 * nothing the plain logger does not already give, which is why entries are built out of a tagged
 * prefix, a headline, and typed {@code key=value} fields:
 * <pre>{@code
 * StyledLog.entry("Investigations", "Opened a murder case")
 *         .field("case", investigation.getTitle())   // Components keep their own colours
 *         .field("attacks", 2)                       // numbers stand out
 *         .field("killer", null)                     // absence reads as "none"
 *         .info(logger);
 * }</pre>
 * The three-argument shortcuts remain for lines that are only a sentence.
 * <p>
 * Every line passes the {@link Level} configured from {@code logging.level} in config.yml before it
 * reaches the console, so the tracing that is worth keeping in the source can be kept out of a
 * normal boot. {@link #debug} is that tracing: it prints only at {@link Level#ALL}.
 */
public final class StyledLog {

    private static final TextColor PREFIX = NamedTextColor.GOLD;
    private static final TextColor PUNCTUATION = NamedTextColor.DARK_GRAY;
    private static final TextColor FIELD_KEY = NamedTextColor.DARK_AQUA;

    private static final TextColor HEADLINE_DEBUG = NamedTextColor.GRAY;
    private static final TextColor HEADLINE_INFO = NamedTextColor.WHITE;
    private static final TextColor HEADLINE_WARN = NamedTextColor.YELLOW;
    private static final TextColor HEADLINE_ERROR = NamedTextColor.RED;

    private static final Level DEFAULT_LEVEL = Level.INFO;

    private static volatile Level level = DEFAULT_LEVEL;

    /**
     * How much of the plugin's own logging reaches the console.
     * <p>
     * Declared quietest first: a line prints when the configured level reaches at least the level
     * the line was written at, so each constant admits everything below it.
     */
    public enum Level {

        /** Nothing at all, including errors. */
        NONE,
        /** Only failures. */
        ERROR,
        /** Failures and anything that will bite later. */
        WARN,
        /** Normal operation: what the plugin found, loaded and decided. */
        INFO,
        /** Everything, including the step-by-step tracing of {@link #debug}. */
        ALL;

        private boolean admits(@NotNull Level lineLevel) {
            return ordinal() >= lineLevel.ordinal();
        }
    }

    private StyledLog() {
    }

    /**
     * Applies {@code logging.level} from config.yml. A blank, missing or unrecognised value keeps
     * {@link Level#INFO}, so a config file that predates this key still logs normally; an
     * unrecognised one says so, because silently logging at a level nobody asked for is worse than
     * the typo.
     *
     * @param logger        the logger to report an unusable value on
     * @param configuredLevel the raw config value, case-insensitive
     */
    public static void configure(@NotNull ComponentLogger logger, @Nullable String configuredLevel) {
        if (configuredLevel == null || configuredLevel.isBlank()) {
            level = DEFAULT_LEVEL;
            return;
        }

        try {
            level = Level.valueOf(configuredLevel.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownLevel) {
            level = DEFAULT_LEVEL;
            // Reported at the default level it just fell back to, so it is guaranteed to be seen.
            warn(logger, "Logging", "Unknown logging.level '" + configuredLevel
                    + "'; expected one of none, error, warn, info, all. Falling back to "
                    + DEFAULT_LEVEL.name().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** The level currently in force. */
    public static @NotNull Level level() {
        return level;
    }

    /**
     * Whether tracing lines would be printed. Worth asking before building an expensive message
     * that exists only for {@link #debug}; the plain call is cheap enough not to need the guard.
     */
    public static boolean isDebugEnabled() {
        return level.admits(Level.ALL);
    }

    /**
     * Tracing kept in the source for the next time something needs following, printed only at
     * {@link Level#ALL}.
     */
    public static void debug(@NotNull ComponentLogger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).debug(logger);
    }

    public static void info(@NotNull ComponentLogger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).info(logger);
    }

    public static void warn(@NotNull ComponentLogger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).warn(logger);
    }

    public static void error(@NotNull ComponentLogger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).error(logger);
    }

    public static void error(@NotNull ComponentLogger logger, @NotNull String prefix, @NotNull String message, @NotNull Throwable throwable) {
        entry(prefix, message).error(logger, throwable);
    }

    /**
     * Prints a component that was built by the caller, if the configured level admits it.
     * <p>
     * The plugin logged plenty of lines straight to the {@link ComponentLogger}, each assembling
     * its own component. Those bypassed the level entirely, so {@code logging.level: none} silenced
     * the lines that went through here and left the rest talking. These overloads are the cheap way
     * back under the level without rewriting every message: the line keeps whatever it was, it just
     * has to get past the level first.
     * <p>
     * New logging is better written with {@link #entry}, which tags and formats it consistently.
     */
    public static void info(@NotNull ComponentLogger logger, @NotNull Component message) {
        if (level.admits(Level.INFO)) {
            logger.info(message);
        }
    }

    public static void warn(@NotNull ComponentLogger logger, @NotNull Component message) {
        if (level.admits(Level.WARN)) {
            logger.warn(message);
        }
    }

    public static void warn(@NotNull ComponentLogger logger, @NotNull Component message, @NotNull Throwable throwable) {
        if (level.admits(Level.WARN)) {
            logger.warn(message, throwable);
        }
    }

    public static void error(@NotNull ComponentLogger logger, @NotNull Component message) {
        if (level.admits(Level.ERROR)) {
            logger.error(message);
        }
    }

    public static void error(@NotNull ComponentLogger logger, @NotNull Component message, @NotNull Throwable throwable) {
        if (level.admits(Level.ERROR)) {
            logger.error(message, throwable);
        }
    }

    /**
     * Starts a log entry that fields can be attached to.
     *
     * @param prefix   the subsystem tag, shown in gold
     * @param headline what happened, in one sentence
     * @return the entry, to be finished with one of its level methods
     */
    public static @NotNull Entry entry(@NotNull String prefix, @NotNull String headline) {
        return new Entry(prefix, headline);
    }

    /**
     * A log line under construction.
     * <p>
     * Has no effect until one of {@link #debug}, {@link #info}, {@link #warn} or {@link #error} is
     * called — there is nothing else to do with it, so the level cannot be forgotten.
     */
    public static final class Entry {

        private final @NotNull String prefix;
        private final @NotNull String headline;
        private final @NotNull List<Field> fields = new ArrayList<>();

        private Entry(@NotNull String prefix, @NotNull String headline) {
            this.prefix = prefix;
            this.headline = headline;
        }

        /**
         * Appends a {@code key=value} field. The value is coloured by what it is, and a
         * {@link Component} value keeps its own formatting instead of being flattened to text.
         *
         * @param key   the field name
         * @param value the value; {@code null} renders as {@code none}
         * @return this entry
         */
        public @NotNull Entry field(@NotNull String key, @Nullable Object value) {
            fields.add(new Field(key, value));
            return this;
        }

        /**
         * Prints only at {@link Level#ALL}, and prints through {@code info}: server consoles ship
         * with slf4j debug output switched off, so a real {@code logger.debug} would go nowhere and
         * the config key would look broken. The grey headline is what marks the line as tracing.
         */
        public void debug(@NotNull ComponentLogger logger) {
            if (level.admits(Level.ALL)) {
                logger.info(render(HEADLINE_DEBUG));
            }
        }

        public void info(@NotNull ComponentLogger logger) {
            if (level.admits(Level.INFO)) {
                logger.info(render(HEADLINE_INFO));
            }
        }

        public void warn(@NotNull ComponentLogger logger) {
            if (level.admits(Level.WARN)) {
                logger.warn(render(HEADLINE_WARN));
            }
        }

        public void error(@NotNull ComponentLogger logger) {
            if (level.admits(Level.ERROR)) {
                logger.error(render(HEADLINE_ERROR));
            }
        }

        public void error(@NotNull ComponentLogger logger, @NotNull Throwable throwable) {
            if (level.admits(Level.ERROR)) {
                logger.error(render(HEADLINE_ERROR), throwable);
            }
        }

        private @NotNull Component render(@NotNull TextColor headlineColor) {
            TextComponent.Builder line = Component.text()
                    .append(Component.text("[", PUNCTUATION))
                    .append(Component.text(prefix, PREFIX, TextDecoration.BOLD))
                    .append(Component.text("] ", PUNCTUATION))
                    .append(Component.text(headline, headlineColor));

            for (Field field : fields) {
                line.append(Component.text("  ", PUNCTUATION))
                        .append(Component.text(field.key(), FIELD_KEY))
                        .append(Component.text("=", PUNCTUATION))
                        .append(renderValue(field.value()));
            }

            return line.build();
        }
    }

    private record Field(@NotNull String key, @Nullable Object value) {}

    /**
     * Colours a value by type, so counts, identifiers and names are told apart without reading them.
     */
    private static @NotNull Component renderValue(@Nullable Object value) {
        return switch (value) {
            case null -> Component.text("none", PUNCTUATION);
            // Already a component: it was styled by whoever built it, and flattening it here would
            // throw away exactly the colour this class exists to preserve.
            case Component component -> component;
            case Boolean bool -> Component.text(bool.toString(), bool ? NamedTextColor.GREEN : NamedTextColor.RED);
            case Number number -> Component.text(number.toString(), NamedTextColor.AQUA);
            // Identifiers are needed but never read: kept dim so they do not drown the line.
            case UUID uuid -> Component.text(uuid.toString(), PUNCTUATION);
            default -> Component.text(String.valueOf(value), NamedTextColor.WHITE);
        };
    }
}
