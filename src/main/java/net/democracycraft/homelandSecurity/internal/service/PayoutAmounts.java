package net.democracycraft.homelandSecurity.internal.service;

import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * How an amount reads when no economy is there to say.
 * <p>
 * Two decimal places and nothing else - no invented currency symbol, because guessing one would be
 * wrong on every server that uses a different one.
 */
final class PayoutAmounts {

    private PayoutAmounts() {
    }

    static @NotNull String plain(double amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }
}
