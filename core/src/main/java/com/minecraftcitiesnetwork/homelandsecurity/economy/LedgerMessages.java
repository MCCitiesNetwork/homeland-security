package com.minecraftcitiesnetwork.homelandsecurity.economy;

import org.jetbrains.annotations.NotNull;

/**
 * Fits a ledger message into Treasury's message column, a {@code VARCHAR} of {@value #MAX_LENGTH}
 * characters: Treasury refuses the whole transfer rather than cut a longer one.
 */
public final class LedgerMessages {

    /** Characters Treasury's ledger stores. */
    static final int MAX_LENGTH = 255;

    private static final @NotNull String ELLIPSIS = "…";

    private LedgerMessages() {
    }

    /**
     * The message, cut to fit and ending in an ellipsis when it was cut. Counted in code points, as
     * MariaDB counts characters, so an emoji is never split in half.
     *
     * @param message the message
     * @return the message, at most {@value #MAX_LENGTH} characters, the length the ledger stores
     */
    public static @NotNull String fit(@NotNull String message) {
        if (message.codePointCount(0, message.length()) <= MAX_LENGTH) {
            return message;
        }
        int end = message.offsetByCodePoints(0, MAX_LENGTH - 1);
        return message.substring(0, end).stripTrailing() + ELLIPSIS;
    }
}
