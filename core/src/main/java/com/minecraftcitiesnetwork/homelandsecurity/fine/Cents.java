package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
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

    /** The largest whole amount that still fits as cents in a {@code long}. */
    public static final long MAX_WHOLE_UNITS = Long.MAX_VALUE / 100L;

    /**
     * The largest fine a staff member may file, in whole units, whether typed into the charge dialog or
     * given to the admin command. Far below {@link #MAX_WHOLE_UNITS}, so the fines on a record add up
     * without wrapping.
     */
    public static final long MAX_FINE_WHOLE_UNITS = 1_000_000L;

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
     * {@code fine} argument give, neither of which takes fractions.
     *
     * @param units the amount in whole units, at most {@link #MAX_WHOLE_UNITS}
     * @return the cents, or 0 for a negative amount
     * @throws ArithmeticException if {@code units} exceeds {@link #MAX_WHOLE_UNITS}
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
