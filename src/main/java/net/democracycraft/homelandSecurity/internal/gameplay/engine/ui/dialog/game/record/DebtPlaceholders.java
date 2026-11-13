package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * The placeholders every debt screen takes from a debt: what is left, the fine, what was paid and
 * when it was levied. A screen adds its own on top - the government, the player, the reason.
 */
public final class DebtPlaceholders {

    private DebtPlaceholders() {
    }

    /** What {@code playerId} still owes in cents; 0 when they owe nothing or fines are not running. */
    public static long owedBy(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
        return plugin.findFineDebts().map(debts -> debts.outstandingCents(playerId)).orElse(0L);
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
