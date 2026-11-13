package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * Reads the Adjust Sentence form: how to change the sentence, and one typed length of time.
 */
public final class AdjustSentenceForm {

    /** What the form read. */
    public sealed interface Result permits Ready, Refused {
    }

    /**
     * The form holds a change to make.
     *
     * @param adjustment how the length applies to the time left
     * @param amountMs   the length, in milliseconds; above zero
     */
    public record Ready(@NotNull JailingManager.SentenceAdjustment adjustment, long amountMs) implements Result {
    }

    /** The duration box held something that is not a length of time. */
    public record Refused() implements Result {
    }

    private AdjustSentenceForm() {
    }

    /**
     * @param adjustmentId the chosen option's id; anything that is not one keeps {@code fallback}
     * @param fallback     the option the form was showing
     * @param typed        what was typed in the duration box
     */
    public static @NotNull Result check(@Nullable String adjustmentId,
                                        @NotNull JailingManager.SentenceAdjustment fallback,
                                        @NotNull String typed) {
        JailingManager.SentenceAdjustment adjustment = adjustmentFromId(adjustmentId).orElse(fallback);
        Parsed<Duration> parsed = TypedAmounts.duration(typed);
        if (parsed instanceof Parsed.Ok<Duration>(Duration length)) {
            return new Ready(adjustment, length.toMillis());
        }
        return new Refused();
    }

    /** The option id for an adjustment: its name in lower case, as the command takes it. */
    public static @NotNull String idOf(@NotNull JailingManager.SentenceAdjustment adjustment) {
        return adjustment.name().toLowerCase(Locale.ROOT);
    }

    /** The adjustment an option id names, or empty for any other text. */
    public static @NotNull Optional<JailingManager.SentenceAdjustment> adjustmentFromId(@Nullable String id) {
        for (JailingManager.SentenceAdjustment adjustment : JailingManager.SentenceAdjustment.values()) {
            if (idOf(adjustment).equals(id)) {
                return Optional.of(adjustment);
            }
        }
        return Optional.empty();
    }
}
