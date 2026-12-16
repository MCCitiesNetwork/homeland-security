package com.minecraftcitiesnetwork.homelandsecurity.api.jail;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Prices and sells the remainder of a jail sentence.
 * <p>
 * A bail is never stored: its price is derived on demand from the prisoner's live remaining time
 * and the current configuration, so changing the rate and reloading re-prices every outstanding
 * bail at once, with nothing to invalidate.
 */
public interface BailService {

    /**
     * Prices the bail of a prisoner.
     *
     * @param prisonerUniqueIdentifier the prisoner to price
     * @return the amount to pay, or empty when they are not serving a sentence or bails are not
     *         operational (disabled or unpriced)
     */
    @NotNull OptionalDouble calculateBail(@NotNull UUID prisonerUniqueIdentifier);

    /**
     * Charges the payer and, when the charge succeeds, releases the prisoner.
     * <p>
     * The price is recomputed here rather than taken from the caller: a dialog shows the amount it
     * had when it was opened, and the sentence keeps running while it is on screen.
     *
     * @param payer                    who pays
     * @param prisonerUniqueIdentifier the prisoner to free
     * @return the outcome, carrying the amount that was charged on success
     */
    @NotNull CompletableFuture<BailResult> payBail(@NotNull Player payer, @NotNull UUID prisonerUniqueIdentifier);

    /**
     * Outcome of a bail payment.
     *
     * @param status the outcome
     * @param amount the amount charged, or for a refused charge the amount that was asked; 0 when no price was worked out
     */
    record BailResult(@NotNull Status status, double amount) {

        public enum Status {
            /** Charged and released. */
            SUCCESS,
            /** The target has no sentence left to buy. */
            NOT_JAILED,
            /** Bails are switched off or have no price configured. */
            DISABLED,
            /** The payer cannot afford the bail. */
            INSUFFICIENT_FUNDS,
            /** The economy took the request but refused it. */
            PAYMENT_FAILED,
            /** No economy is connected to take the money. */
            PAYMENT_UNAVAILABLE
        }

        public boolean isSuccess() {
            return status == Status.SUCCESS;
        }

        public static @NotNull BailResult success(double amount) {
            return new BailResult(Status.SUCCESS, amount);
        }

        public static @NotNull BailResult of(@NotNull Status status) {
            return new BailResult(status, 0.0);
        }
    }
}
