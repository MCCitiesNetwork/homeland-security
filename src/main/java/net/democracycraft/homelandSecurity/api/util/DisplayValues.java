package net.democracycraft.homelandSecurity.api.util;

import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Renders domain values as text meant for a player.
 * <p>
 * Placeholders used to be filled straight from Java: {@code getStatus().name()} put
 * {@code NOT_REPORTED} on screen, {@code String.valueOf(boolean)} put {@code false}, and a
 * timestamp arrived as epoch milliseconds. Every one of those is an internal representation
 * leaking through the menu layer, in the same way raw UUIDs were.
 * <p>
 * Labels are configured in display-config.yml and applied here, so a value formats identically in
 * every menu, command and message that shows it - and translating the plugin is a config edit
 * rather than a code change. Values may carry MiniMessage markup: placeholders are substituted
 * before the template is parsed.
 *
 * @see PlayerNames
 * @see CaseReference
 */
public final class DisplayValues {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final long MINUTE_MILLIS = 60_000L;
    private static final long HOUR_MILLIS = 60 * MINUTE_MILLIS;
    private static final long DAY_MILLIS = 24 * HOUR_MILLIS;
    private static final long MONTH_MILLIS = 30 * DAY_MILLIS;

    private static final DateTimeFormatter DEFAULT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private static volatile Map<InvestigationStatus, String> statusLabels = Map.of();
    private static volatile Map<InvestigationStatus, String> statusColors = Map.of();
    private static volatile Map<DeathCause, String> deathCauseLabels = Map.of();
    private static volatile Map<Hazard, String> hazardLabels = Map.of();
    private static volatile String yesText = "Yes";
    private static volatile String noText = "No";
    private static volatile DateTimeFormatter dateFormat = DEFAULT_DATE_FORMAT;

    private DisplayValues() {
    }

    /**
     * Applies display-config.yml. Any label left blank falls back to a readable form of the
     * constant name, so a config file missing a key never puts SCREAMING_CASE on screen.
     */
    public static void configure(
            @NotNull Map<InvestigationStatus, String> configuredStatusLabels,
            @NotNull Map<InvestigationStatus, String> configuredStatusColors,
            @NotNull Map<DeathCause, String> configuredDeathCauseLabels,
            @Nullable String configuredYesText,
            @Nullable String configuredNoText,
            @Nullable String configuredDateFormat
    ) {
        statusLabels = new EnumMap<>(configuredStatusLabels);
        statusColors = new EnumMap<>(configuredStatusColors);
        deathCauseLabels = new EnumMap<>(configuredDeathCauseLabels);
        yesText = isBlank(configuredYesText) ? "Yes" : configuredYesText;
        noText = isBlank(configuredNoText) ? "No" : configuredNoText;
        dateFormat = parseDateFormat(configuredDateFormat);
    }

    /**
     * The words, without any colour the label carries.
     * <p>
     * This is what a placeholder gets, because a placeholder's value is inserted as literal text -
     * markup in it would be shown rather than applied. A screen that can render the colour asks for
     * {@link #statusMarkup(InvestigationStatus)} instead.
     */
    public static @NotNull String status(@Nullable InvestigationStatus status) {
        return plain(statusMarkup(status));
    }

    /**
     * The label as configured, colour and all, for a caller that will parse it.
     */
    public static @NotNull String statusMarkup(@Nullable InvestigationStatus status) {
        if (status == null) {
            return humanise("UNKNOWN");
        }
        String label = statusLabels.get(status);
        return isBlank(label) ? humanise(status.name()) : label;
    }

    /**
     * The label as a component, for a slot that takes one.
     */
    public static @NotNull Component statusComponent(@Nullable InvestigationStatus status) {
        return MINI_MESSAGE.deserialize(statusMarkup(status));
    }

    /**
     * The bare colour tag of a status - {@code <green>}, {@code <red>} - for a row that says the
     * status by tinting the case name instead of spending width on a status word. Composed into
     * templates before parsing, never bound as a value.
     */
    public static @NotNull String statusColorTag(@Nullable InvestigationStatus status) {
        if (status == null) {
            return "<white>";
        }
        String color = statusColors.get(status);
        return isBlank(color) ? "<white>" : color;
    }

    /**
     * Applies the hazard names in display-config.yml. Apart from {@link #configure} so that adding
     * them changed no signature another plugin may already call.
     */
    public static void configureHazards(@NotNull Map<Hazard, String> configuredHazardLabels) {
        hazardLabels = new EnumMap<>(configuredHazardLabels);
    }

    /** What a hazard is called, without any colour the label carries. */
    public static @NotNull String hazard(@Nullable Hazard hazard) {
        if (hazard == null) {
            return humanise("UNKNOWN");
        }
        String label = hazardLabels.get(hazard);
        return plain(isBlank(label) ? humanise(hazard.name()) : label);
    }

    public static @NotNull String deathCause(@Nullable DeathCause deathCause) {
        return plain(deathCauseMarkup(deathCause));
    }

    public static @NotNull String deathCauseMarkup(@Nullable DeathCause deathCause) {
        if (deathCause == null) {
            return humanise("UNKNOWN");
        }
        String label = deathCauseLabels.get(deathCause);
        return isBlank(label) ? humanise(deathCause.name()) : label;
    }

    public static @NotNull Component deathCauseComponent(@Nullable DeathCause deathCause) {
        return MINI_MESSAGE.deserialize(deathCauseMarkup(deathCause));
    }

    public static @NotNull String yesNo(boolean value) {
        return plain(yesNoMarkup(value));
    }

    public static @NotNull String yesNoMarkup(boolean value) {
        return value ? yesText : noText;
    }

    public static @NotNull String dateTime(long epochMilliUtc) {
        return dateFormat.format(Instant.ofEpochMilli(epochMilliUtc));
    }

    /**
     * How long ago something happened, worded for a reader rather than a clock.
     * <p>
     * Police work is driven by recency, and "3 hours ago" answers "is this still worth chasing"
     * in a way a timestamp does not. The relative wording is only kept while it stays useful:
     * past a month, "6 weeks ago" is vaguer than the date it replaces, so the date comes back.
     * A single unit throughout - "2 days ago", never "2 days 4 hours ago" - because the reader is
     * skimming a list for the outlier, not measuring.
     */
    public static @NotNull String since(long epochMilliUtc) {
        long elapsed = System.currentTimeMillis() - epochMilliUtc;

        // A clock skew or a row written a moment ago should read as now, not as a negative age.
        if (elapsed < MINUTE_MILLIS) {
            return "just now";
        }
        if (elapsed < HOUR_MILLIS) {
            return plural(elapsed / MINUTE_MILLIS, "minute");
        }
        if (elapsed < DAY_MILLIS) {
            return plural(elapsed / HOUR_MILLIS, "hour");
        }
        if (elapsed < MONTH_MILLIS) {
            return plural(elapsed / DAY_MILLIS, "day");
        }
        return dateTime(epochMilliUtc);
    }

    private static @NotNull String plural(long count, @NotNull String unit) {
        return count + " " + unit + (count == 1 ? "" : "s") + " ago";
    }

    /**
     * Drops any markup the label carries, leaving the words.
     * <p>
     * A label is allowed to be styled, and most places that show one cannot apply the style - a
     * value bound into a message is literal text by design, and a dialog title is not parsed per
     * value. Rendering then dropping the styling gives those places the words rather than the tags.
     */
    private static @NotNull String plain(@NotNull String markup) {
        return PlainTextComponentSerializer.plainText().serialize(MINI_MESSAGE.deserialize(markup));
    }

    /**
     * The name of a locked section as a player would say it, not as the enum spells it.
     */
    public static @NotNull String section(@Nullable InvestigationSection section) {
        return section == null ? humanise("UNKNOWN") : humanise(section.name());
    }

    /**
     * NOT_REPORTED becomes "Not reported". Only ever reached when a label is missing, so it is a
     * safety net rather than the intended output.
     */
    private static @NotNull String humanise(@NotNull String constantName) {
        String spaced = constantName.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private static @NotNull DateTimeFormatter parseDateFormat(@Nullable String pattern) {
        if (isBlank(pattern)) {
            return DEFAULT_DATE_FORMAT;
        }
        try {
            return DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault());
        } catch (IllegalArgumentException invalidPattern) {
            return DEFAULT_DATE_FORMAT;
        }
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.isBlank();
    }
}
