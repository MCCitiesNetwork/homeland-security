package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.Test;

/**
 * What the Pay All confirmation states, for a balance below, equal to and above what is owed.
 */
class PayAllQuoteTest {

    private static final long OWED = 123_456L;

    @Test
    void aBalanceBelowTheTotalCoversPartOfIt() {
        PayAllQuote quote = PayAllQuote.of(OWED, 40_017L);

        Assertions.assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.PART);
        Assertions.assertThat(quote.coveredCents()).isEqualTo(40_017L);
        Assertions.assertThat(quote.leftCents()).isEqualTo(83_439L);
    }

    @Test
    void aBalanceEqualToTheTotalCoversAllOfIt() {
        PayAllQuote quote = PayAllQuote.of(OWED, OWED);

        Assertions.assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.ALL);
        Assertions.assertThat(quote.coveredCents()).isEqualTo(OWED);
        Assertions.assertThat(quote.leftCents()).isZero();
    }

    @Test
    void aBalanceAboveTheTotalCoversOnlyTheTotal() {
        PayAllQuote quote = PayAllQuote.of(OWED, 9_000_001L);

        Assertions.assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.ALL);
        Assertions.assertThat(quote.coveredCents()).isEqualTo(OWED);
        Assertions.assertThat(quote.leftCents()).isZero();
    }

    @Test
    void anEmptyBalanceCoversNothing() {
        PayAllQuote quote = PayAllQuote.of(OWED, 0L);

        Assertions.assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.NONE);
        Assertions.assertThat(quote.coveredCents()).isZero();
        Assertions.assertThat(quote.leftCents()).isEqualTo(OWED);
    }
}
