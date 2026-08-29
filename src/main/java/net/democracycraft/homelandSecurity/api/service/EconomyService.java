package net.democracycraft.homelandSecurity.api.service;

import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * Takes money from players through whatever economy the server runs.
 * <p>
 * The economy is a soft dependency: when none is connected every charge resolves to
 * {@link ChargeResult#UNAVAILABLE} instead of failing, so features that cost money refuse the
 * transaction rather than handing their goods out for free.
 */
public interface EconomyService {

    /**
     * Whether an economy is connected and can be charged right now.
     * <p>
     * Only a snapshot: economy plugins register with Vault at their own pace, so a service that is
     * unavailable at boot may well be available later. Callers that only need to know whether a
     * charge went through should just read the {@link ChargeResult}.
     *
     * @return true when money can currently be taken
     */
    boolean isAvailable();

    /**
     * Takes an amount from a player's balance.
     *
     * @param payer  whose balance to take from
     * @param amount how much to take; zero or less is a no-op that succeeds
     * @return the outcome of the transaction
     */
    @NotNull CompletableFuture<ChargeResult> charge(@NotNull OfflinePlayer payer, double amount);

    /**
     * Outcome of a charge.
     */
    enum ChargeResult {
        /** The money was taken. */
        SUCCESS,
        /** The payer does not have that much. */
        INSUFFICIENT_FUNDS,
        /** The economy took the request but refused it. */
        REFUSED,
        /** No economy is connected to take the money. */
        UNAVAILABLE
    }
}
