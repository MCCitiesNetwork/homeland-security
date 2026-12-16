package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;

import java.util.Locale;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @DisplayName("an amount is rounded half up to two decimal places")
    void roundsHalfUpToTwoPlaces() {
        Assertions.assertThat(Money.payable(12.344)).isEqualTo(12.34);
        Assertions.assertThat(Money.payable(12.345)).isEqualTo(12.35);
        // 1.005 is stored a hair under itself; read as its digits it still rounds up.
        Assertions.assertThat(Money.payable(1.005)).isEqualTo(1.01);
        Assertions.assertThat(Money.payable(6.8518635)).isEqualTo(6.85);
    }

    @Test
    @DisplayName("an amount already in cents is left alone")
    void leavesWholeCentsAlone() {
        Assertions.assertThat(Money.payable(125.0)).isEqualTo(125.0);
        Assertions.assertThat(Money.payable(0.1 + 0.2)).isEqualTo(0.3);
    }

    @Test
    @DisplayName("nothing, less than nothing and not a number are all nothing")
    void refusesWhatIsNotAnAmount() {
        Assertions.assertThat(Money.payable(0)).isZero();
        Assertions.assertThat(Money.payable(-4.5)).isZero();
        Assertions.assertThat(Money.payable(Double.NaN)).isZero();
    }

    @Test
    @DisplayName("an amount no long of cents can hold is known to be too large, and payable throws rather than read it as nothing")
    void anAbsurdAmountFailsLoudly() {
        Assertions.assertThat(Money.isTooLargeToHold(1e300)).isTrue();
        Assertions.assertThat(Money.isTooLargeToHold(Double.POSITIVE_INFINITY)).isTrue();
        Assertions.assertThat(Money.isTooLargeToHold((double) Cents.MAX_WHOLE_UNITS)).isTrue();
        Assertions.assertThat(Money.isTooLargeToHold(1_000_000.0)).isFalse();
        Assertions.assertThat(Money.isTooLargeToHold(Double.NaN)).isFalse();
        Assertions.assertThatThrownBy(() -> Money.payable(1e300)).isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> Money.payable(Double.POSITIVE_INFINITY)).isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThat(Money.payable(Math.nextDown((double) Cents.MAX_WHOLE_UNITS))).isPositive();
    }

    @Test
    @DisplayName("an amount that is only read, never charged, reads as the largest one held")
    void forDisplayNeverThrows() {
        Assertions.assertThat(Money.forDisplay(1e300)).isPositive();
        Assertions.assertThat(Money.forDisplay(6.8518635)).isEqualTo(6.85);
        Assertions.assertThat(Money.forDisplay(Double.POSITIVE_INFINITY)).isPositive();
    }

    @Test
    @DisplayName("a ceiling is rounded down, so an amount held to it never exceeds what was configured")
    void aCeilingRoundsDown() {
        Assertions.assertThat(Money.payableAtMost(15.555)).isEqualTo(15.55);
        Assertions.assertThat(Money.payableAtMost(15.559)).isEqualTo(15.55);
        Assertions.assertThat(Money.payableAtMost(15.5)).isEqualTo(15.5);
        Assertions.assertThat(Money.payableAtMost(0.004)).isZero();
        Assertions.assertThat(Money.payableAtMost(-1)).isZero();
        Assertions.assertThat(Money.payableAtMost(Double.NaN)).isZero();
        Assertions.assertThat(Money.payableAtMost(1e300)).isPositive();
    }

    @Test
    @DisplayName("with no economy to ask, an amount reads with two places and thousands apart, in any locale")
    void plainFormat() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("es-CR"));
            Assertions.assertThat(PayoutAmounts.plain(1234.5)).isEqualTo("1,234.50");
            Assertions.assertThat(PayoutAmounts.plain(Money.payable(0.999))).isEqualTo("1.00");
            Assertions.assertThat(PayoutAmounts.plain(6.85)).isEqualTo("6.85");
            Assertions.assertThat(PayoutAmounts.plain(125)).isEqualTo("125.00");
        } finally {
            Locale.setDefault(before);
        }
    }
}
