package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.PayoutService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Takes fine money out of a player's balance and pays it into a government's account.
 * <p>
 * The reverse of {@link PayoutService}, and Treasury only: a fine is owed to a particular government,
 * and only Treasury has a government account to pay it into and a ledger to say why. Without
 * Treasury every call answers {@link Result#UNAVAILABLE}; fines are still recorded as owed, and
 * nothing is taken until Treasury is there.
 *
 * <h2>Two steps, not one</h2>
 * Reading how much can be taken and moving it are separate calls, so the caller can write down the
 * amount it is about to move before moving it. A crash between the two then leaves a record of an
 * attempt, which is retried with the same amount and the same key rather than guessed at again.
 * <p>
 * Every future completes on a thread of the implementation's choosing, and all but
 * {@link #displayName}'s never exceptionally.
 */
public interface FineCollectionService {

    /**
     * Whether money can be collected right now.
     * <p>
     * A snapshot: Treasury registers its service while the server is still enabling.
     *
     * @return true when a collection could currently go through
     */
    boolean isAvailable();

    /**
     * How much can be taken from a player toward a debt: the smaller of their balance and the
     * amount owed, in whole cents rounded down so the balance is never overdrawn.
     *
     * @param payer   whose balance to read
     * @param upToCents the most to take, which is what is still owed
     * @return the cents that can be taken; 0 when the balance is empty or nothing could be read
     */
    @NotNull CompletableFuture<Long> amountToTake(@NotNull UUID payer, long upToCents);

    /**
     * Moves an amount from a player's personal balance to a government's account.
     *
     * @param payer         whose balance is drawn down
     * @param government    the government owed: a Treasury account id, or the UUID owning a
     *                      government account, exactly as the jail region's flag names it
     * @param cents         how much to move; zero or less moves nothing and answers
     *                      {@link Result#NOTHING_TO_TAKE}
     * @param ledgerMessage what the government's transaction history will show
     * @param attemptKey    identifies this one attempt. The same key must never be sent with a
     *                      different amount: Treasury uses it to refuse a duplicate
     * @return the outcome
     */
    @NotNull CompletableFuture<Result> transfer(
            @NotNull UUID payer,
            @NotNull String government,
            long cents,
            @NotNull String ledgerMessage,
            @NotNull String attemptKey);

    /**
     * What a government is called, for a line a player reads.
     *
     * @param government the government as the region flag names it
     * @return its account's display name, or null when Treasury has no such government, it has no
     *         name, or Treasury is not there to ask (not installed, or not registered yet). Never the
     *         raw flag value, which may be a UUID. The future fails only when Treasury is there and
     *         fails to read it, an outage, so a caller leaves the name out and asks again rather than
     *         keeping it as nameless
     */
    @NotNull CompletableFuture<@Nullable String> displayName(@NotNull String government);

    /**
     * Outcome of a transfer.
     */
    enum Result {
        /** The money moved and the ledger entry was written. */
        COLLECTED,
        /** There was nothing to move: the amount was zero, or the balance ran out before it moved. */
        NOTHING_TO_TAKE,
        /** The government named has no account to pay into. */
        NO_GOVERNMENT,
        /** Treasury took the request and refused it for some other reason. */
        REFUSED,
        /** Treasury is not connected, so nothing can be collected. */
        UNAVAILABLE
    }
}
