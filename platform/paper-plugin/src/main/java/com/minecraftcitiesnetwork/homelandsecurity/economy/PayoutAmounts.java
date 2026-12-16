package com.minecraftcitiesnetwork.homelandsecurity.economy;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/**
 * How an amount reads when no economy is there to say.
 * <p>
 * Two decimal places and nothing else - no invented currency symbol, because guessing one would be
 * wrong on every server that uses a different one.
 */
final class PayoutAmounts {

    private PayoutAmounts() {
    }

    /**
     * The amount as it is shown, which the caller has already rounded with {@link Money#payable}.
     * <p>
     * Not the shared {@code CurrencyFormatter}: it formats with the server's default locale, so a
     * server set to Spanish would read 1.234,50 here and 1,234.50 in everything else.
     */
    static @NotNull String plain(double amount) {
        return String.format(Locale.ROOT, "%,.2f", amount);
    }
}
