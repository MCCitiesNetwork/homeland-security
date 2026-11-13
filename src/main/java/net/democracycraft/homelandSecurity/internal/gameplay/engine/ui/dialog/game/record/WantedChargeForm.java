package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;

/**
 * The checks on the File Charges form, before the victim is looked up.
 * <p>
 * The fields are checked in the order the form shows them, and the first one that fails is named.
 */
public final class WantedChargeForm {

    /** Typed into the jail time box to add no time. */
    private static final String NO_TIME = "0";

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
     * {@code 0} for none. The fine is a whole number of dollars.
     */
    public static @NotNull Result check(
            @Nullable String reason, @Nullable String victim, @Nullable String jailTime, @Nullable String fine) {
        if (reason == null || reason.isBlank()) {
            return new Refused(Field.REASON);
        }
        if (victim == null || victim.isBlank()) {
            return new Refused(Field.VICTIM);
        }
        Integer minutes = sentenceMinutes(jailTime == null ? "" : jailTime);
        if (minutes == null) {
            return new Refused(Field.JAIL_TIME);
        }
        if (!(TypedAmounts.wholeDollarsAsCents(fine == null ? "" : fine) instanceof Parsed.Ok<Long>(Long cents))) {
            return new Refused(Field.FINE);
        }
        return new Ready(reason.strip(), victim.strip(), minutes, cents);
    }

    /** The jail time in whole minutes, or {@code null} when it is not a length the charge can carry. */
    private static @Nullable Integer sentenceMinutes(@NotNull String typed) {
        if (typed.strip().equals(NO_TIME)) {
            return 0;
        }
        if (!(TypedAmounts.duration(typed) instanceof Parsed.Ok<Duration>(Duration length))) {
            return null;
        }
        // A charge stores whole minutes. A part of a minute would be lost, so it is refused.
        if (length.toSecondsPart() != 0 || length.toNanosPart() != 0 || length.toMinutes() > Integer.MAX_VALUE) {
            return null;
        }
        return (int) length.toMinutes();
    }
}
