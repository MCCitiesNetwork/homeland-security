package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.LongestJailTime;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.OptionalInt;

/**
 * The checks on the File Charges form, before the victim is looked up.
 * <p>
 * The fields are checked in the order the form shows them, and the first one that fails is named.
 */
public final class WantedChargeForm {

    /** A field of the form. */
    public enum Field {
        REASON,
        VICTIM,
        JAIL_TIME,
        FINE
    }

    /** What the form's checks found. */
    public sealed interface Result permits Ready, Refused {
    }

    /**
     * Every field holds a value the charge can use.
     *
     * @param reason          the reason, without spaces around it
     * @param victim          the victim's name or UUID as typed, without spaces around it
     * @param sentenceMinutes the jail time the charge adds, in whole minutes
     * @param fineCents       the fine, in cents
     */
    public record Ready(@NotNull String reason, @NotNull String victim, int sentenceMinutes, long fineCents)
            implements Result {
    }

    /**
     * A field holds something the charge cannot use.
     *
     * @param field the first field that failed
     */
    public record Refused(@NotNull Field field) implements Result {
    }

    private WantedChargeForm() {
    }

    /**
     * Checks what was typed into the form.
     * <p>
     * The jail time is a length such as {@code 30m}, {@code 2h} or {@code 1d}, in whole minutes, or
     * none, however it is written: {@code 0}, {@code 0m}, {@code 0h 0m}. The fine is a whole number of dollars.
     */
    public static @NotNull Result check(
            @NotNull String reason, @NotNull String victim, @NotNull String jailTime, @NotNull String fine,
            @NotNull LongestJailTime longestJailTime) {
        if (reason.isBlank()) {
            return new Refused(Field.REASON);
        }
        if (victim.isBlank()) {
            return new Refused(Field.VICTIM);
        }
        OptionalInt minutes = sentenceMinutes(jailTime, longestJailTime);
        if (minutes.isEmpty()) {
            return new Refused(Field.JAIL_TIME);
        }
        if (!(TypedAmounts.wholeDollarsAsCents(fine) instanceof Parsed.Ok<Long>(Long cents))) {
            return new Refused(Field.FINE);
        }
        return new Ready(reason.strip(), victim.strip(), minutes.getAsInt(), cents);
    }

    /** The jail time in whole minutes, or empty when it is not a length the charge can carry. */
    private static @NotNull OptionalInt sentenceMinutes(@NotNull String typed, @NotNull LongestJailTime longest) {
        if (TypedAmounts.readsAsZero(typed)) {
            return OptionalInt.of(0);
        }
        if (!(longest.read(typed) instanceof Parsed.Ok<Duration>(Duration length))) {
            return OptionalInt.empty();
        }
        // A charge stores whole minutes. A part of a minute would be lost, so it is refused.
        if (length.toSecondsPart() != 0 || length.toNanosPart() != 0 || length.toMinutes() > Integer.MAX_VALUE) {
            return OptionalInt.empty();
        }
        return OptionalInt.of((int) length.toMinutes());
    }
}
