package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form;

import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import java.time.Duration;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import org.jetbrains.annotations.NotNull;

/**
 * Reads the amounts a player types into a form: a length of time, or a fine in whole dollars.
 */
public final class TypedAmounts {

    /**
     * The largest fine a form accepts, in whole dollars.
     */
    public static final long MAX_FINE_DOLLARS = 1_000_000L;

    private static final int MAX_FINE_DIGITS = String.valueOf(MAX_FINE_DOLLARS).length();

    /**
     * The most digits a whole-number box reads, so every number it accepts fits in an {@code int}.
     */
    public static final int MAX_WHOLE_NUMBER_DIGITS = 9;

    private TypedAmounts() {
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
     * Reads a fine in whole dollars, such as {@code 420} or {@code $420}, as cents. Spaces around
     * it are ignored. Cents, a negative amount and more than {@link #MAX_FINE_DOLLARS} are refused.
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
        if (dollars > MAX_FINE_DOLLARS) {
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
