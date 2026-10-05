package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.PayoutService;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fines and debts are counted in whole cents.
 * <p>
 * A {@code double} cannot hold most two-decimal amounts exactly, and a debt paid off in a hundred
 * small collections would drift by a cent or more. A {@code long} of cents adds up exactly, and is
 * turned into money only where it leaves the plugin: into Treasury, or into a line a player reads.
 */
public final class Cents {

    private Cents() {
    }

    /**
     * An amount of money as cents, rounded half up, never negative.
     *
     * @param amount the amount in whole units, as a config file or a slider gives it
     * @return the cents, or 0 for a negative or non-finite amount
     */
    public static long of(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            return 0L;
        }
        return BigDecimal.valueOf(amount).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /**
     * A whole amount of money as cents: what the charge dialog's slider and the admin command's
     * {@code --fine} give, neither of which takes fractions.
     *
     * @param units the amount in whole units
     * @return the cents, or 0 for a negative amount
     */
    public static long ofWholeUnits(long units) {
        return units <= 0L ? 0L : Math.multiplyExact(units, 100L);
    }

    /**
     * Cents as an exact two-decimal amount, the form Treasury takes.
     *
     * @param cents the cents
     * @return the amount
     */
    public static @NotNull BigDecimal toAmount(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }

    /**
     * An amount in cents, rounded down: what can be taken out of a balance without overdrawing it.
     *
     * @param amount the amount, as Treasury reports a balance
     * @return the whole cents it holds, or 0 when it holds none or is negative
     */
    public static long floorOf(@NotNull BigDecimal amount) {
        if (amount.signum() <= 0) {
            return 0L;
        }
        return amount.movePointRight(2).setScale(0, RoundingMode.DOWN).longValueExact();
    }

    /**
     * Cents written the way the server's economy writes money.
     *
     * @param payouts the service whose formatter to use
     * @param cents   the cents
     * @return the formatted amount
     */
    public static @NotNull String format(@NotNull PayoutService payouts, long cents) {
        return payouts.format(toAmount(cents).doubleValue());
    }
}
