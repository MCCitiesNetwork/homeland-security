package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The placeholders every debt screen takes from a debt: what is left, the fine, what was paid and
 * when it was levied. A screen adds its own on top - the government, the player, the reason.
 */
public final class DebtPlaceholders {

    private DebtPlaceholders() {
    }

    /** {@code %left%}, {@code %fine%}, {@code %paid%} and {@code %date%} for {@code debt}. */
    public static @NotNull Map<String, String> of(@NotNull FineDebt debt, @NotNull PayoutService payouts) {
        return Map.of(
                "%left%", Cents.format(payouts, debt.remainingCents()),
                "%fine%", Cents.format(payouts, debt.amountCents()),
                "%paid%", Cents.format(payouts, debt.paidCents()),
                "%date%", DisplayValues.dateTime(debt.leviedAtEpochMs()));
    }
}
