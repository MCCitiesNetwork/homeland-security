package com.minecraftcitiesnetwork.homelandsecurity.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Console logging through the server's own {@link Logger}, the one operators read and filter.
 * <p>
 * An entry is a tagged prefix, a headline, and {@code key=value} fields, written as plain text:
 * <pre>{@code
 * StyledLog.entry("Investigations", "Opened a murder case")
 *         .field("case", investigation.title())   // a Component is written as its plain text
 *         .field("attacks", 2)
 *         .field("killer")                           // no value reads as "none"
 *         .info(logger);
 * }</pre>
 * prints {@code [Investigations] Opened a murder case  case=F524-367B  attacks=2  killer=none}.
 * The shortcuts that take a prefix and a message are for lines that are only a sentence. A failure is
 * logged with its exception: pass the {@link Throwable} and leave its message out of the text.
 * <p>
 * Every line passes the {@link Verbosity} configured from {@code logging.level} in config.yml before it
 * reaches the console, so the tracing that is worth keeping in the source can be kept out of a
 * normal boot. {@code debug} is that tracing: it prints only at {@link Verbosity#ALL}.
 */
public final class StyledLog {

    private static final @NotNull Verbosity DEFAULT_LEVEL = Verbosity.INFO;

    /** What a field with no value reads as. */
    private static final @NotNull String NONE = "none";

    private static volatile @NotNull Verbosity level = DEFAULT_LEVEL;

    /**
     * How much of the plugin's own logging reaches the console.
     * <p>
     * Declared quietest first: a line prints when the configured level reaches at least the level
     * the line was written at, so each constant admits everything below it.
     */
    public enum Verbosity {

        /** Nothing at all, including errors. */
        NONE,
        /** Only failures. */
        ERROR,
        /** Failures and anything that will bite later. */
        WARN,
        /** Normal operation: what the plugin found, loaded and decided. */
        INFO,
        /** Everything, including the step-by-step tracing of {@code debug}. */
        ALL;

        private boolean admits(@NotNull Verbosity lineLevel) {
            return ordinal() >= lineLevel.ordinal();
        }
    }

    private StyledLog() {
    }

    /**
     * Applies {@code logging.level} from config.yml. A blank, missing or unrecognised value keeps
     * {@link Verbosity#INFO}, so an operator who empties the value still gets normal logging; an
     * unrecognised one says so, because silently logging at a level nobody asked for is worse than
     * the typo.
     *
     * @param logger        the logger to report an unusable value on
     * @param configuredLevel the raw config value, case-insensitive
     */
    public static void configure(@NotNull Logger logger, @NotNull String configuredLevel) {
        if (configuredLevel.isBlank()) {
            level = DEFAULT_LEVEL;
            return;
        }

        try {
            level = Verbosity.valueOf(configuredLevel.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownLevel) {
            level = DEFAULT_LEVEL;
            // Reported at the default level it just fell back to, so it is guaranteed to be seen.
            warn(logger, "Logging", "Unknown logging.level '" + configuredLevel
                    + "'; expected one of none, error, warn, info, all. Falling back to "
                    + DEFAULT_LEVEL.name().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** The level currently in force, which a test reads to see what a config file applied. */
    public static @NotNull Verbosity level() {
        return level;
    }

    /**
     * Tracing kept in the source for the next time something needs following, printed only at
     * {@link Verbosity#ALL}.
     */
    public static void debug(@NotNull Logger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).debug(logger);
    }

    /** Tracing with the exception behind it, printed only at {@link Verbosity#ALL}. */
    public static void debug(@NotNull Logger logger, @NotNull String prefix, @NotNull String message, @NotNull Throwable throwable) {
        entry(prefix, message).debug(logger, throwable);
    }

    public static void info(@NotNull Logger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).info(logger);
    }

    public static void warn(@NotNull Logger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).warn(logger);
    }

    public static void warn(@NotNull Logger logger, @NotNull String prefix, @NotNull String message, @NotNull Throwable throwable) {
        entry(prefix, message).warn(logger, throwable);
    }

    /**
     * Warns of a failure that is an ordinary outcome and is handled, on a path that can repeat: one line, the message
     * then ": " and the failure's own message, with the stack trace only at {@link Verbosity#ALL}.
     * Anything that means something is broken uses {@code warn} or {@code error} with the Throwable instead.
     */
    public static void warnExpected(@NotNull Logger logger, @NotNull String prefix, @NotNull String message, @NotNull Throwable expected) {
        warn(logger, prefix, message + ": " + Failures.messageOf(expected));
        debug(logger, prefix, "The stack trace of the failure above", expected);
    }

    public static void error(@NotNull Logger logger, @NotNull String prefix, @NotNull String message) {
        entry(prefix, message).error(logger);
    }

    public static void error(@NotNull Logger logger, @NotNull String prefix, @NotNull String message, @NotNull Throwable throwable) {
        entry(prefix, message).error(logger, throwable);
    }

    /**
     * Starts a log entry that fields can be attached to.
     *
     * @param prefix   the subsystem tag, written in square brackets before the headline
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
         * Appends a {@code key=value} field. A {@link Component} value is flattened to its plain text.
         *
         * @param key   the field name
         * @param value the value
         * @return this entry
         */
        public @NotNull Entry field(@NotNull String key, @NotNull Object value) {
            fields.add(new Field(key, value));
            return this;
        }

        /**
         * Appends a {@code key=none} field, for a value there is none of.
         *
         * @param key the field name
         * @return this entry
         */
        public @NotNull Entry field(@NotNull String key) {
            return field(key, NONE);
        }

        /**
         * Prints only at {@link Verbosity#ALL}, and prints through {@code info}: server consoles ship
         * with output below info switched off, so a real {@code logger.fine} would go nowhere and
         * the config key would look broken.
         */
        public void debug(@NotNull Logger logger) {
            if (level.admits(Verbosity.ALL)) {
                logger.info(render());
            }
        }

        /** Prints at {@link Verbosity#ALL}, with the exception, through {@code info} as {@link #debug(Logger)} does. */
        public void debug(@NotNull Logger logger, @NotNull Throwable throwable) {
            if (level.admits(Verbosity.ALL)) {
                logger.log(Level.INFO, render(), throwable);
            }
        }

        public void info(@NotNull Logger logger) {
            if (level.admits(Verbosity.INFO)) {
                logger.info(render());
            }
        }

        public void warn(@NotNull Logger logger) {
            if (level.admits(Verbosity.WARN)) {
                logger.warning(render());
            }
        }

        public void warn(@NotNull Logger logger, @NotNull Throwable throwable) {
            if (level.admits(Verbosity.WARN)) {
                logger.log(Level.WARNING, render(), throwable);
            }
        }

        public void error(@NotNull Logger logger) {
            if (level.admits(Verbosity.ERROR)) {
                logger.severe(render());
            }
        }

        public void error(@NotNull Logger logger, @NotNull Throwable throwable) {
            if (level.admits(Verbosity.ERROR)) {
                logger.log(Level.SEVERE, render(), throwable);
            }
        }

        private @NotNull String render() {
            StringBuilder line = new StringBuilder("[").append(prefix).append("] ").append(headline);
            for (Field field : fields) {
                line.append("  ").append(field.key()).append('=').append(renderValue(field.value()));
            }
            return line.toString();
        }
    }

    private record Field(@NotNull String key, @NotNull Object value) {}

    private static @NotNull String renderValue(@NotNull Object value) {
        return switch (value) {
            case Component component -> plain(component);
            default -> String.valueOf(value);
        };
    }

    private static @NotNull String plain(@NotNull Component message) {
        return PlainTextComponentSerializer.plainText().serialize(message);
    }
}
