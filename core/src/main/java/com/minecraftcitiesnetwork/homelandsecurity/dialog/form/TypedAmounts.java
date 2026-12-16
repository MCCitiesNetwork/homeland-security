package com.minecraftcitiesnetwork.homelandsecurity.dialog.form;

import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import java.time.Duration;
import java.util.regex.Pattern;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import org.jetbrains.annotations.NotNull;

/**
 * Reads the amounts a player types into a form: a length of time, or a fine in whole dollars.
 */
public final class TypedAmounts {

    /** The longest length {@link #duration} reads, in minutes: the 365,000 days the library takes. */
    public static final long LONGEST_READABLE_MINUTES = 365_000L * 24L * 60L;

    private static final int MAX_FINE_DIGITS = String.valueOf(Cents.MAX_FINE_WHOLE_UNITS).length();

    /**
     * The most digits a whole-number box reads, so every number it accepts fits in an {@code int}.
     */
    public static final int MAX_WHOLE_NUMBER_DIGITS = 9;

    /**
     * How much of a whole-number box is read: one digit more than {@link #wholeNumber} accepts, by
     * {@link #readLength}.
     */
    public static final int WHOLE_NUMBER_READ_LENGTH = readLength(MAX_WHOLE_NUMBER_DIGITS);

    private static final @NotNull Pattern ZERO_RUN = Pattern.compile("0+");

    private TypedAmounts() {
    }

    /**
     * How much of a box that takes an amount to read: one character more than the box holds. What a
     * modified client sends past the box then arrives too long for the amount to parse, and is
     * refused. Cut to the box's own length, it would arrive as an amount the box accepts.
     *
     * @param boxLength the length the box was made with
     * @return the length to read it at
     */
    public static int readLength(int boxLength) {
        return boxLength + 1;
    }

    /**
     * Reads a length of time such as {@code 30m}, {@code 2h} or {@code 1d}. Spaces around it are
     * ignored. A blank box or a length of zero is refused.
     *
     * @param typed what the player typed
     * @return the length of time, or a refusal holding what was typed
     */
    public static @NotNull Parsed<Duration> duration(@NotNull String typed) {
        try {
            return new Parsed.Ok<>(DurationParserUtil.parse(typed.strip()));
        } catch (IllegalArgumentException refused) {
            // The library has no non-throwing way to ask whether text is a duration. It throws
            // this for every input it refuses, including blank text and a total of zero.
            return new Parsed.Refused<>(typed);
        }
    }

    /**
     * Whether a length of time is written and totals zero: {@code 0}, {@code 0m} or {@code 0h 0m}.
     * {@link #duration} refuses a zero total as it refuses a malformed length, so a form that lets
     * zero stand for "no time" asks this first. Spaces anywhere are ignored. A blank box is not zero,
     * and neither is anything {@link #duration} would refuse for its form, such as {@code 0 minutes}.
     *
     * @param typed what the player typed
     * @return true when it is a length of time whose every amount is zero
     */
    public static boolean readsAsZero(@NotNull String typed) {
        String compact = typed.replaceAll("\\s+", "");
        String digits = compact.replaceAll("\\D", "");
        boolean onlyZeroDigits = !digits.isEmpty() && digits.chars().allMatch(digit -> digit == '0');
        if (!onlyZeroDigits) {
            return false;
        }
        // A bare number has no unit for the parser to read, and a bare zero is still a zero.
        // Otherwise the text with each run of zeros made a 1 is a length when the zeros were amounts.
        return digits.length() == compact.length()
                || duration(ZERO_RUN.matcher(compact).replaceAll("1")) instanceof Parsed.Ok<Duration>;
    }

    /**
     * Reads a jail time: a length of time as {@link #duration} reads it, of no more than
     * {@code longest}. A form used to take any length, so {@code 99999d} was a sentence.
     *
     * @param typed   what the player typed
     * @param longest the longest allowed for one thing - a wanted point, a jailing - which is more
     *                than nothing; {@link LongestJailTime} is where there may be none
     * @return the jail time, or a refusal holding what was typed
     */
    public static @NotNull Parsed<Duration> jailTime(@NotNull String typed, @NotNull Duration longest) {
        Parsed<Duration> parsed = duration(typed);
        if (parsed instanceof Parsed.Ok<Duration>(Duration length) && length.compareTo(longest) > 0) {
            return new Parsed.Refused<>(typed);
        }
        return parsed;
    }

    /**
     * Reads a fine in whole dollars, such as {@code 420} or {@code $420}, as cents. Spaces around
     * it are ignored. Cents, a negative amount and more than {@link Cents#MAX_FINE_WHOLE_UNITS} are refused.
     *
     * @param typed what the player typed
     * @return the fine in cents, or a refusal holding what was typed
     */
    public static @NotNull Parsed<Long> wholeDollarsAsCents(@NotNull String typed) {
        String digits = typed.strip();
        if (digits.startsWith("$")) {
            digits = digits.substring(1);
        }
        if (digits.isEmpty() || digits.length() > MAX_FINE_DIGITS || !digits.chars().allMatch(TypedAmounts::isAsciiDigit)) {
            return new Parsed.Refused<>(typed);
        }
        long dollars = Long.parseLong(digits);
        if (dollars > Cents.MAX_FINE_WHOLE_UNITS) {
            return new Parsed.Refused<>(typed);
        }
        return new Parsed.Ok<>(Cents.ofWholeUnits(dollars));
    }

    /**
     * Reads a whole number of 0 or more, such as a detective's progress points. Spaces around it
     * are ignored. A blank box, a sign, a fraction and more than {@link #MAX_WHOLE_NUMBER_DIGITS}
     * digits are refused.
     *
     * @param typed what the player typed
     * @return the number, or a refusal holding what was typed
     */
    public static @NotNull Parsed<Integer> wholeNumber(@NotNull String typed) {
        String digits = typed.strip();
        if (digits.isEmpty() || digits.length() > MAX_WHOLE_NUMBER_DIGITS
                || !digits.chars().allMatch(TypedAmounts::isAsciiDigit)) {
            return new Parsed.Refused<>(typed);
        }
        return new Parsed.Ok<>(Integer.parseInt(digits));
    }

    private static boolean isAsciiDigit(int character) {
        return character >= '0' && character <= '9';
    }
}
