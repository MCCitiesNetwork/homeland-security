package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * What the Pay All confirmation states, for a balance below, equal to and above what is owed.
 */
class PayAllQuoteTest {

    private static final long OWED = 123_456L;

    @Test
    void aBalanceBelowTheTotalCoversPartOfIt() {
        PayAllQuote quote = PayAllQuote.of(OWED, 40_017L);

        assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.PART);
        assertThat(quote.coveredCents()).isEqualTo(40_017L);
        assertThat(quote.leftCents()).isEqualTo(83_439L);
    }

    @Test
    void aBalanceEqualToTheTotalCoversAllOfIt() {
        PayAllQuote quote = PayAllQuote.of(OWED, OWED);

        assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.ALL);
        assertThat(quote.coveredCents()).isEqualTo(OWED);
        assertThat(quote.leftCents()).isZero();
    }

    @Test
    void aBalanceAboveTheTotalCoversOnlyTheTotal() {
        PayAllQuote quote = PayAllQuote.of(OWED, 9_000_001L);

        assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.ALL);
        assertThat(quote.coveredCents()).isEqualTo(OWED);
        assertThat(quote.leftCents()).isZero();
    }

    @Test
    void anEmptyBalanceCoversNothing() {
        PayAllQuote quote = PayAllQuote.of(OWED, 0L);

        assertThat(quote.coverage()).isEqualTo(PayAllQuote.Coverage.NONE);
        assertThat(quote.coveredCents()).isZero();
        assertThat(quote.leftCents()).isEqualTo(OWED);
    }
}
