package net.democracycraft.homelandSecurity.internal.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Player-facing duration formatting, shared by every surface that shows a time span
 * (jail sentences, tool cooldowns, dialogs).
 */
public final class DurationUtil {

    /** Matches one {@code <number><unit>} chunk of a duration, e.g. the {@code 30m} in {@code 1h30m}. */
    private static final Pattern DURATION_CHUNK = Pattern.compile("(\\d+)([smhd])");

    private DurationUtil() {
    }

    /**
     * Parses a duration written the way it is displayed: {@code 45s}, {@code 90m}, {@code 1h30m},
     * {@code 2d}, in any order and with or without spaces.
     * <p>
     * A unit is required on every number. A bare {@code 30} is rejected rather than guessed at,
     * because the callers are sentencing commands where reading minutes as hours is the difference
     * between a slap and an afternoon.
     *
     * @param raw the text to parse
     * @return the duration in milliseconds, or empty when the text is not a duration
     */
    public static @NotNull OptionalLong parseMillis(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return OptionalLong.empty();
        }

        String value = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        Matcher matcher = DURATION_CHUNK.matcher(value);

        long total = 0L;
        int consumed = 0;
        while (matcher.find()) {
            // Anything between chunks means the text is not purely a duration; refuse the whole
            // thing rather than silently honouring the part that happened to match.
            if (matcher.start() != consumed) {
                return OptionalLong.empty();
            }
            consumed = matcher.end();

            long amount;
            try {
                amount = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException tooLarge) {
                return OptionalLong.empty();
            }

            total += switch (matcher.group(2)) {
                case "s" -> TimeUnit.SECONDS.toMillis(amount);
                case "m" -> TimeUnit.MINUTES.toMillis(amount);
                case "h" -> TimeUnit.HOURS.toMillis(amount);
                case "d" -> TimeUnit.DAYS.toMillis(amount);
                default -> 0L;
            };
        }

        if (consumed != value.length() || total <= 0) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(total);
    }

    /**
     * Formats a duration as e.g. {@code 1h 23m 45s}, dropping leading zero units.
     *
     * @param millis the duration in milliseconds; negative values read as zero
     * @return the formatted duration
     */
    public static @NotNull String format(long millis) {
        long totalSeconds = Math.max(0, millis) / 1000;
        long hours = TimeUnit.SECONDS.toHours(totalSeconds);
        long minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60;
        long seconds = totalSeconds % 60;

        StringBuilder formatted = new StringBuilder();
        if (hours > 0) {
            formatted.append(hours).append("h ");
        }
        if (hours > 0 || minutes > 0) {
            formatted.append(minutes).append("m ");
        }
        formatted.append(seconds).append("s");
        return formatted.toString();
    }
}
