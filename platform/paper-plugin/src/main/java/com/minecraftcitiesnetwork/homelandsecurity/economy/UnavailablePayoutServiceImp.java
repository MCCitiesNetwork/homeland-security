package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What the plugin uses when Treasury is not installed.
 * <p>
 * Refuses every payout rather than pretending one happened, so nobody is quietly paid nothing. The
 * work itself is unaffected: arrests still jail and cases still close, because a payout is never a
 * precondition for either.
 */
public class UnavailablePayoutServiceImp implements PayoutService {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public @NotNull CompletableFuture<PayoutResult> pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage) {
        return CompletableFuture.completedFuture(PayoutResult.UNAVAILABLE);
    }

    @Override
    public @NotNull String format(double amount) {
        return PayoutAmounts.plain(Money.forDisplay(amount));
    }
}
