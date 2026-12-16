package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One fine levied at a jailing, and how much of it has been paid.
 * <p>
 * Immutable: every change is a new value, so the arithmetic here is plain and testable, and
 * {@link FineDebts} decides when a new value replaces the old one. Money is in whole cents.
 *
 * @param debtUuid            identifies the debt
 * @param debtor              who owes it
 * @param government          who it is owed to, as the jail region's flag names it
 * @param jailChangeUuid      the JAIL or RECAPTURE history entry that levied it; empty for a row
 *                            stored without one
 * @param reason              what it was for, as the debtor reads it; empty when it was not given
 * @param amountCents         what is owed in total
 * @param paidCents           what has been collected toward it
 * @param refundedCents       what has been paid back after a case it answered for was erased
 * @param leviedAtEpochMs     when it was levied
 * @param settledAtEpochMs    when it was settled - nothing more will be collected; empty while it
 *                            is not
 * @param attemptNumber       how many collections have been tried
 * @param pendingAttemptCents the amount of a collection sent and not yet confirmed; empty when none is
 */
public record FineDebt(
        @NotNull UUID debtUuid,
        @NotNull UUID debtor,
        @NotNull String government,
        @NotNull Optional<UUID> jailChangeUuid,
        @NotNull Optional<String> reason,
        long amountCents,
        long paidCents,
        long refundedCents,
        long leviedAtEpochMs,
        @NotNull OptionalLong settledAtEpochMs,
        int attemptNumber,
        @NotNull OptionalLong pendingAttemptCents
) {

    public FineDebt {
        Objects.requireNonNull(debtUuid, "debtUuid");
        Objects.requireNonNull(debtor, "debtor");
        Objects.requireNonNull(government, "government");
        Objects.requireNonNull(jailChangeUuid, "jailChangeUuid");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(settledAtEpochMs, "settledAtEpochMs");
        Objects.requireNonNull(pendingAttemptCents, "pendingAttemptCents");
        amountCents = Math.max(0L, amountCents);
        paidCents = Math.max(0L, paidCents);
        refundedCents = Math.max(0L, refundedCents);
        attemptNumber = Math.max(0, attemptNumber);
    }

    /**
     * A fine just levied: nothing paid, nothing tried.
     */
    public static @NotNull FineDebt levied(
            @NotNull UUID debtor,
            @NotNull String government,
            @NotNull UUID jailChangeUuid,
            @NotNull String reason,
            long amountCents,
            long nowEpochMs) {
        return new FineDebt(UUID.randomUUID(), debtor, government, Optional.of(jailChangeUuid), Optional.of(reason),
                amountCents, 0L, 0L, nowEpochMs, OptionalLong.empty(), 0, OptionalLong.empty());
    }

    /**
     * A fine just levied for no stated reason: nothing paid, nothing tried.
     */
    public static @NotNull FineDebt levied(
            @NotNull UUID debtor,
            @NotNull String government,
            @NotNull UUID jailChangeUuid,
            long amountCents,
            long nowEpochMs) {
        return new FineDebt(UUID.randomUUID(), debtor, government, Optional.of(jailChangeUuid), Optional.empty(),
                amountCents, 0L, 0L, nowEpochMs, OptionalLong.empty(), 0, OptionalLong.empty());
    }

    /** Whether nothing more will be collected. */
    public boolean settled() {
        return settledAtEpochMs.isPresent();
    }

    /** What is still owed. */
    public long remainingCents() {
        return settled() ? 0L : Math.max(0L, amountCents - paidCents);
    }

    /**
     * The key of the current collection attempt, which Treasury uses to refuse a duplicate.
     * <p>
     * It changes with every attempt and never within one: the retry of an attempt a crash left
     * pending sends this same key with this same amount, so Treasury can tell it from a new payment.
     */
    public @NotNull String attemptKey() {
        return "homelandsecurity:fine:" + debtUuid + ":" + attemptNumber;
    }

    /** About to send this amount to Treasury. Written down before it is sent. */
    public @NotNull FineDebt withPending(long cents) {
        return new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, amountCents, paidCents,
                refundedCents, leviedAtEpochMs, settledAtEpochMs, attemptNumber, OptionalLong.of(cents));
    }

    /**
     * The pending amount was taken. Settles the debt once it is paid in full.
     *
     * @param cents      what was taken
     * @param nowEpochMs the time, if this settles it
     */
    public @NotNull FineDebt withPayment(long cents, long nowEpochMs) {
        long paid = paidCents + Math.max(0L, cents);
        return new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, amountCents, paid,
                refundedCents, leviedAtEpochMs, settledAt(paid >= amountCents, nowEpochMs),
                attemptNumber + 1, OptionalLong.empty());
    }

    /** The pending amount was definitely not taken. The next attempt gets a new key. */
    public @NotNull FineDebt withFailedAttempt() {
        return new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, amountCents, paidCents,
                refundedCents, leviedAtEpochMs, settledAtEpochMs, attemptNumber + 1, OptionalLong.empty());
    }

    /** Settled by staff without collecting the rest. */
    public @NotNull FineDebt forgiven(long nowEpochMs) {
        return new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, amountCents, paidCents,
                refundedCents, leviedAtEpochMs, settledAt(true, nowEpochMs), attemptNumber, OptionalLong.empty());
    }

    /**
     * Takes part of the fine away because a case it answered for was erased.
     * <p>
     * The share cancels what is still unpaid first, and only the part of it already collected is
     * owed back to the debtor. Eight hundred fined, three hundred paid, a five hundred share erased:
     * three hundred is still owed and there is nothing to refund. The same debt with seven hundred
     * paid: it is settled at three hundred, and four hundred goes back.
     *
     * @param shareCents what the erased charges were fined
     * @param nowEpochMs the time, if this settles it
     * @return the debt after the erasure, and what is owed back
     */
    public @NotNull Erased eraseShare(long shareCents, long nowEpochMs) {
        long share = Math.max(0L, Math.min(shareCents, amountCents));
        long newAmount = amountCents - share;
        long refund = Math.max(0L, paidCents - newAmount);
        long paid = paidCents - refund;
        FineDebt after = new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, newAmount, paid,
                refundedCents, leviedAtEpochMs, settledAt(paid >= newAmount, nowEpochMs),
                attemptNumber, pendingAttemptCents);
        return new Erased(after, refund);
    }

    /** A refund went through. */
    public @NotNull FineDebt withRefund(long cents) {
        return new FineDebt(debtUuid, debtor, government, jailChangeUuid, reason, amountCents, paidCents,
                refundedCents + Math.max(0L, cents), leviedAtEpochMs, settledAtEpochMs,
                attemptNumber, pendingAttemptCents);
    }

    /** When the debt is settled after a change: as before once it was, now if the change settles it. */
    private @NotNull OptionalLong settledAt(boolean paidOff, long nowEpochMs) {
        if (settledAtEpochMs.isPresent()) {
            return settledAtEpochMs;
        }
        return paidOff ? OptionalLong.of(nowEpochMs) : OptionalLong.empty();
    }

    /**
     * A debt after part of it was erased, and what the debtor is owed back.
     *
     * @param debt        the debt after the erasure
     * @param refundCents what to pay back to the debtor, zero when nothing was over-collected
     */
    public record Erased(@NotNull FineDebt debt, long refundCents) {
    }
}
