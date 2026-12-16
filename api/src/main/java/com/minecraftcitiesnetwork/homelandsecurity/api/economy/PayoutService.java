package com.minecraftcitiesnetwork.homelandsecurity.api.economy;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Pays police work out of a government's treasury.
 * <p>
 * Distinct from {@link EconomyService}, which only takes money. A payout is a transfer with a
 * payer: some government's account is drawn down by exactly what the officer receives.
 * <p>
 * Treasury does that properly - a real government account, and the reason written into its
 * transaction history where it can be audited later. Vault has neither account types nor a ledger,
 * so it treats the government as an ordinary balance and discards the reason; it is the fallback,
 * not the equal. With neither installed every payout is {@link PayoutResult#UNAVAILABLE}.
 *
 * <h2>Paying is never a precondition</h2>
 * An arrest and a solved case are police work that happened; the payout is bookkeeping about it.
 * Every failure here is reported and logged, and none of them undoes the arrest or reopens the
 * case. Callers must not wait on the returned future before completing the thing being paid for.
 */
public interface PayoutService {

    /**
     * Whether payouts can be made right now.
     * <p>
     * A snapshot: Treasury registers its service while the server is still enabling, so an
     * unavailable service at boot may well be available later.
     *
     * @return true when a payout could currently go through
     */
    boolean isAvailable();

    /**
     * Moves money from a government's account to a player.
     *
     * @param government    identifies the paying government, whose account is drawn down: either a
     *                       Treasury account id, or the UUID that owns its government account. What
     *                       a given backend can make of it is its own business - see the
     *                       implementations.
     * @param recipient     who is being paid
     * @param amount        how much; zero or less is a no-op that succeeds
     * @param ledgerMessage what the government's transaction history will show, e.g.
     *                      {@code "Arrest of Steve (wanted level 3)"}
     * @return the outcome, never completing exceptionally
     */
    @NotNull CompletableFuture<PayoutResult> pay(
            @NotNull String government,
            @NotNull UUID recipient,
            double amount,
            @NotNull String ledgerMessage);

    /**
     * Renders an amount the way the server's economy writes money.
     * <p>
     * So that a line telling an officer what they earned reads in the same currency as every other
     * balance they see, rather than as a bare number the plugin made up.
     *
     * @param amount the amount to render
     * @return the formatted amount, falling back to two decimal places when no economy can say
     */
    @NotNull String format(double amount);

    /**
     * Outcome of a payout.
     */
    enum PayoutResult {
        /** The money moved and the ledger entry was written. */
        SUCCESS,
        /** The amount was zero or less, so nothing was owed. */
        NOTHING_OWED,
        /** No paying government could be resolved, or the one named has no account to pay from. */
        NO_GOVERNMENT,
        /** The government's account does not hold that much. */
        INSUFFICIENT_FUNDS,
        /** Treasury took the request and refused it. */
        REFUSED,
        /** Treasury is not connected, so no payout can be made. */
        UNAVAILABLE
    }
}
