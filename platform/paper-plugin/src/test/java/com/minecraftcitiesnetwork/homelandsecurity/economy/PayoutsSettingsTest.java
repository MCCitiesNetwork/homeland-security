package com.minecraftcitiesnetwork.homelandsecurity.economy;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PayoutsSettingsTest {

    private static PayoutsSettings settings(double arrestMaximum) {
        return new PayoutsSettings(true, 10.004, 3.333, arrestMaximum, 20.006, 1.111, 2.222, 0, "", "");
    }

    @Test
    @DisplayName("what an arrest is worth is an amount an economy can pay: two decimal places")
    void anArrestIsWorthWholeCents() {
        // 10.004 + 3.333 * 4 = 23.336. The line an officer reads and the transfer both take this
        // number, so it is rounded here, once.
        Assertions.assertThat(settings(0).forArrest(4)).isEqualTo(23.34);
    }

    @Test
    @DisplayName("a solved case is worth whole cents too")
    void aSolvedCaseIsWorthWholeCents() {
        // 20.006 + 1.111 * 3 + 2.222 * 2 = 27.783
        Assertions.assertThat(settings(0).forSolvedCase(3, 2)).isEqualTo(27.78);
    }

    @Test
    @DisplayName("a ceiling with more than two places is rounded down, so it is never exceeded")
    void theCeilingIsRoundedDown() {
        // The amount is 23.34, over the ceiling of 15.555. Rounded to the nearest cent the ceiling
        // would be 15.56, half a cent more than the operator allowed; down, it is 15.55.
        Assertions.assertThat(settings(15.555).forArrest(4)).isEqualTo(15.55);
    }

    @Test
    @DisplayName("an amount under the ceiling is not changed by it")
    void anAmountUnderTheCeilingStays() {
        Assertions.assertThat(settings(15.555).forArrest(0)).isEqualTo(10.0);
        Assertions.assertThat(settings(1000.999).forArrest(4)).isEqualTo(23.34);
    }

    @Test
    @DisplayName("a ceiling caps an amount too large to hold, and pays the ceiling")
    void aCeilingCapsAnAbsurdAmount() {
        PayoutsSettings huge = new PayoutsSettings(true, 1e300, 0, 100, 1e300, 0, 0, 100, "", "");
        Assertions.assertThat(huge.forArrest(4)).isEqualTo(100.0);
        Assertions.assertThat(huge.forSolvedCase(1, 1)).isEqualTo(100.0);
    }

    @Test
    @DisplayName("with no ceiling an amount too large to hold comes out as it is, for the payout service to refuse")
    void noCeilingLeavesAnAbsurdAmountToBeRefused() {
        PayoutsSettings huge = new PayoutsSettings(true, 1e300, 0, 0, 1e300, 0, 0, 0, "", "");
        Assertions.assertThat(Money.isTooLargeToHold(huge.forArrest(4))).isTrue();
        Assertions.assertThat(Money.isTooLargeToHold(huge.forSolvedCase(1, 1))).isTrue();
    }
}
