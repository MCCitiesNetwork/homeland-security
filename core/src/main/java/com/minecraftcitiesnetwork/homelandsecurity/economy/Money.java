package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;

import java.math.BigDecimal;

/**
 * An amount of money as an economy can take it: two decimal places.
 * <p>
 * Bail and payouts are worked out from rates, so they come with more places than that. An economy
 * refuses or mangles the extra, and the price a player was shown is then not what was taken. So an
 * amount is rounded once, where it is worked out, and that one number is both shown and charged.
 * <p>
 * The rounding is {@link Cents}': an amount here is its cents read back as a {@code double}, so
 * there is one rule for both. Fines and debts are not held as a {@code double}: they are whole
 * cents, because a debt is added up and paid off in parts, and has to come out exact.
 * <p>
 * An amount above what a {@code long} of cents holds is not an amount an economy can hold. {@link #payable}
 * throws for one, so whoever pays or charges asks {@link #isTooLargeToHold} first and refuses it with a
 * warning; it is never read as nothing, which would charge nothing and give the goods away.
 */
public final class Money {

    /**
     * The largest amount that still fits as cents. {@link Cents#MAX_WHOLE_UNITS} as a double rounds up
     * past what a {@code long} holds, so the double below it is the bound.
     */
    private static final double LARGEST = Math.nextDown((double) Cents.MAX_WHOLE_UNITS);

    private Money() {
    }

    /**
     * An amount rounded half up to two decimal places.
     *
     * @param amount the amount as a rate or a config file gives it
     * @return the amount to show and to charge, or 0 for a negative or {@code NaN} amount
     * @throws IllegalArgumentException when the amount is too large to hold: a caller asks
     *         {@link #isTooLargeToHold} first and refuses, so a forgotten check fails loudly and never
     *         turns a refusal into a free price
     */
    public static double payable(double amount) {
        if (isTooLargeToHold(amount)) {
            throw new IllegalArgumentException("An amount of " + amount + " is too large to hold as cents");
        }
        return Cents.toAmount(Cents.of(amount)).doubleValue();
    }

    /**
     * A ceiling rounded down to two decimal places, so an amount held to it never exceeds what was
     * configured. A floor rounds up instead, through {@link #payable}.
     *
     * @param ceiling the largest amount allowed, as a config file gives it
     * @return the ceiling in whole cents, or 0 for a negative or non-finite one; a ceiling above
     *         what cents hold is that
     */
    public static double payableAtMost(double ceiling) {
        if (!Double.isFinite(ceiling) || ceiling <= 0) {
            return 0;
        }
        double held = Math.min(ceiling, LARGEST);
        return Cents.toAmount(Cents.floorOf(BigDecimal.valueOf(held))).doubleValue();
    }

    /**
     * An amount as it is written to a player, for a line that only reads: {@link #payable}, except that
     * a too large amount reads as the largest one held, since nothing is charged or paid by it.
     *
     * @param amount the amount
     * @return the amount to write
     */
    public static double forDisplay(double amount) {
        return payable(Math.min(amount, LARGEST));
    }

    /**
     * Whether an amount is more than a {@code long} of cents holds. Nothing real costs that much,
     * so it is a mistake in a config file, and is refused rather than paid as some other amount.
     *
     * @param amount the amount
     * @return true for an amount above what a {@code long} of cents holds, infinity included
     */
    public static boolean isTooLargeToHold(double amount) {
        return amount > LARGEST;
    }
}
