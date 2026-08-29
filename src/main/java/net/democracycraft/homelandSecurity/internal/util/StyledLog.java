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
 */
public final class StyledLog {

    private static final TextColor PREFIX = NamedTextColor.GOLD;
    private static final TextColor PUNCTUATION = NamedTextColor.DARK_GRAY;
    private static final TextColor FIELD_KEY = NamedTextColor.DARK_AQUA;

    private static final TextColor HEADLINE_INFO = NamedTextColor.WHITE;
    private static final TextColor HEADLINE_WARN = NamedTextColor.YELLOW;
    private static final TextColor HEADLINE_ERROR = NamedTextColor.RED;

    private StyledLog() {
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
     * Has no effect until one of {@link #info}, {@link #warn} or {@link #error} is called — there is
     * nothing else to do with it, so the level cannot be forgotten.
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

        public void info(@NotNull ComponentLogger logger) {
            logger.info(render(HEADLINE_INFO));
        }

        public void warn(@NotNull ComponentLogger logger) {
            logger.warn(render(HEADLINE_WARN));
        }

        public void error(@NotNull ComponentLogger logger) {
            logger.error(render(HEADLINE_ERROR));
        }

        public void error(@NotNull ComponentLogger logger, @NotNull Throwable throwable) {
            logger.error(render(HEADLINE_ERROR), throwable);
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
