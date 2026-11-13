package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The lines every void screen shares: why a void was refused, why it failed, and that its records
 * were not cleared. Each is shown at the top of the screen the player lands on. A screen has its own
 * line only for what is truly its own, such as what a finished void took off.
 */
public final class VoidReplies {

    private VoidReplies() {
    }

    /** Why an action failed, for the top of a screen: the refusal's own line, or {@code voided.failed} with the error. */
    public static @NotNull Component failureText(@NotNull Throwable failure) {
        Throwable cause = Failures.unwrap(failure);
        if (cause instanceof VoidRefusedException refused) {
            return refusalText(refused.refusal());
        }
        return Messages.withoutPrefix(MessageKeys.VOIDED_FAILED, Messages.value("error", Failures.messageOf(failure)));
    }

    /** Why an action was refused before it was tried, such as a stale click, for the top of a screen. */
    public static @NotNull Component refusalText(@NotNull VoidRefusal refusal) {
        return Messages.withoutPrefix(keyOf(refusal));
    }

    /** That the void stands but its records were not cleared, and why, for the top of a screen. */
    public static @NotNull Component recordsNotClearedText(@NotNull Throwable failure) {
        return Messages.withoutPrefix(MessageKeys.VOIDED_RECORDS_NOT_CLEARED, Messages.value("error", Failures.messageOf(failure)));
    }

    /** The {@code messages.yml} key of the refusal's line. */
    public static @NotNull String keyOf(@NotNull VoidRefusal refusal) {
        return switch (refusal) {
            case REASON_BLANK -> MessageKeys.VOIDED_REFUSAL_REASON_BLANK;
            case CASE_NOT_LOADED -> MessageKeys.VOIDED_REFUSAL_CASE_NOT_LOADED;
            case ALREADY_VOIDED -> MessageKeys.VOIDED_REFUSAL_ALREADY_VOIDED;
            case NOTHING_TO_TAKE_OFF -> MessageKeys.VOIDED_REFUSAL_NOTHING_TO_TAKE_OFF;
            case IN_PROGRESS -> MessageKeys.VOIDED_REFUSAL_IN_PROGRESS;
            case NOT_VOIDED -> MessageKeys.VOIDED_REFUSAL_NOT_VOIDED;
            case RECORDS_ALREADY_CLEARED -> MessageKeys.VOIDED_REFUSAL_RECORDS_ALREADY_CLEARED;
            case RECORDS_NOT_CLEARED -> MessageKeys.VOIDED_REFUSAL_RECORDS_NOT_CLEARED;
            case ALREADY_UPHELD -> MessageKeys.VOIDED_REFUSAL_ALREADY_UPHELD;
            case NOT_A_CASE_VOID -> MessageKeys.VOIDED_REFUSAL_NOT_A_CASE_VOID;
            case CASE_ROWS_GONE -> MessageKeys.VOIDED_REFUSAL_CASE_ROWS_GONE;
        };
    }
}
