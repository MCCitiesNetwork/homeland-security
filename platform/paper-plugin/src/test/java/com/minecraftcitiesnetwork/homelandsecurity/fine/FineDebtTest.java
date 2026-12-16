package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * The arithmetic of one fine: paying it off, and taking part of it back when a case is erased.
 * <p>
 * Wrong here is money: a debt that settles early lets somebody off, one that never settles is
 * collected forever, and an erasure that refunds the wrong part pays out of a government's treasury
 * for nothing.
 */
class FineDebtTest {

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    @Test
    @DisplayName("a payment short of the fine leaves the rest owed and the debt open")
    void aShortPaymentLeavesTheRestOwed() {
        FineDebt paid = debt(80_000L, 0L).withPending(30_000L).withPayment(30_000L, T0 + 5_000);

        Assertions.assertThat(paid.remainingCents()).isEqualTo(50_000L);
        Assertions.assertThat(paid.settled()).isFalse();
        Assertions.assertThat(paid.settledAtEpochMs()).isEmpty();
        Assertions.assertThat(paid.pendingAttemptCents()).as("a confirmed payment is no longer pending").isEmpty();
    }

    @Test
    @DisplayName("the payment that clears the fine settles it, at the time it cleared")
    void theLastPaymentSettlesIt() {
        FineDebt paid = debt(80_000L, 50_000L).withPayment(30_000L, T0 + 9_000);

        Assertions.assertThat(paid.remainingCents()).isZero();
        Assertions.assertThat(paid.settled()).isTrue();
        Assertions.assertThat(paid.settledAtEpochMs()).hasValue(T0 + 9_000);
    }

    @Test
    @DisplayName("every attempt gets its own key, and a pending one keeps its key")
    void eachAttemptHasItsOwnKey() {
        FineDebt fresh = debt(80_000L, 0L);
        FineDebt pending = fresh.withPending(10_000L);
        FineDebt failed = pending.withFailedAttempt();
        FineDebt paid = pending.withPayment(10_000L, T0);

        Assertions.assertThat(pending.attemptKey()).as("writing the amount down is not a new attempt").isEqualTo(fresh.attemptKey());
        Assertions.assertThat(failed.attemptKey()).isNotEqualTo(fresh.attemptKey());
        Assertions.assertThat(paid.attemptKey()).isNotEqualTo(fresh.attemptKey());
        Assertions.assertThat(failed.pendingAttemptCents()).isEmpty();
    }

    @Test
    @DisplayName("an erased share cancels what is unpaid first, so nothing is refunded while any of it is")
    void anErasedShareCancelsTheUnpaidPartFirst() {
        FineDebt.Erased erased = debt(80_000L, 30_000L).eraseShare(50_000L, T0 + 1_000);

        Assertions.assertThat(erased.refundCents()).isZero();
        Assertions.assertThat(erased.debt().amountCents()).isEqualTo(30_000L);
        Assertions.assertThat(erased.debt().paidCents()).isEqualTo(30_000L);
        Assertions.assertThat(erased.debt().settled()).as("what is left of it was already paid").isTrue();
    }

    @Test
    @DisplayName("an erased share larger than what is unpaid refunds only the over-collected part")
    void anErasedShareRefundsOnlyWhatWasOverCollected() {
        FineDebt.Erased erased = debt(80_000L, 70_000L).eraseShare(50_000L, T0 + 1_000);

        Assertions.assertThat(erased.refundCents()).isEqualTo(40_000L);
        Assertions.assertThat(erased.debt().amountCents()).isEqualTo(30_000L);
        Assertions.assertThat(erased.debt().paidCents()).isEqualTo(30_000L);
        Assertions.assertThat(erased.debt().settled()).isTrue();
    }

    @Test
    @DisplayName("erasing the whole of a fully paid fine refunds all of it")
    void erasingAPaidFineRefundsAllOfIt() {
        FineDebt.Erased erased = debt(80_000L, 80_000L).eraseShare(Long.MAX_VALUE, T0 + 1_000);

        Assertions.assertThat(erased.refundCents()).isEqualTo(80_000L);
        Assertions.assertThat(erased.debt().amountCents()).isZero();
        Assertions.assertThat(erased.debt().paidCents()).isZero();
    }

    @Test
    @DisplayName("a share of zero changes nothing and refunds nothing")
    void aZeroShareChangesNothing() {
        FineDebt before = debt(80_000L, 30_000L);
        FineDebt.Erased erased = before.eraseShare(0L, T0 + 1_000);

        Assertions.assertThat(erased.refundCents()).isZero();
        Assertions.assertThat(erased.debt()).isEqualTo(before);
    }

    @Test
    @DisplayName("a refund is added to what was refunded and leaves what is owed alone")
    void aRefundIsRecorded() {
        FineDebt refunded = debt(80_000L, 30_000L).withRefund(12_345L).withRefund(55L);

        Assertions.assertThat(refunded.refundedCents()).isEqualTo(12_400L);
        Assertions.assertThat(refunded.remainingCents()).isEqualTo(50_000L);
    }

    private static FineDebt debt(long amountCents, long paidCents) {
        return new FineDebt(Players.named("debt"), Players.ALICE, "4021", Optional.of(Players.named("jailing")),
                Optional.of("Murder of Steve"), amountCents, paidCents, 0L, T0, OptionalLong.empty(), 2, OptionalLong.empty());
    }
}
