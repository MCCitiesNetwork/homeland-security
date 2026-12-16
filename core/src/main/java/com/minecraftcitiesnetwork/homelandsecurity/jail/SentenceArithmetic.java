package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager.SentenceAdjustment;
import org.jetbrains.annotations.NotNull;

/**
 * The one rule for what a sentence adjustment leaves. The jail applies it, and the admin command
 * reports by it, so the two never disagree about the new time.
 */
public final class SentenceArithmetic {

    private SentenceArithmetic() {
    }

    /**
     * What the player owes after an adjustment.
     *
     * @param adjustment  how the time changes
     * @param remainingMs what they owed before
     * @param amountMs    the amount adjusted by
     * @return the time left, never below zero
     */
    public static long appliedTo(@NotNull SentenceAdjustment adjustment, long remainingMs, long amountMs) {
        return switch (adjustment) {
            case ADD -> remainingMs + amountMs;
            case REDUCE -> Math.max(0L, remainingMs - amountMs);
            case SET -> amountMs;
        };
    }
}
