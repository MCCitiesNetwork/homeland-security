package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CentsWholeUnitsTest {

    @Test
    @DisplayName("the largest whole amount a command accepts still fits as cents")
    void theLargestWholeAmountFits() {
        Assertions.assertThat(Cents.ofWholeUnits(Cents.MAX_WHOLE_UNITS)).isEqualTo(Cents.MAX_WHOLE_UNITS * 100L);
    }

    @Test
    @DisplayName("one more than the largest does not fit, which is why the argument is bounded")
    void oneMoreDoesNotFit() {
        Assertions.assertThatThrownBy(() -> Cents.ofWholeUnits(Cents.MAX_WHOLE_UNITS + 1L))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("a whole amount is a hundred cents each, and a negative one is nothing")
    void wholeUnitsAreAHundredCentsEach() {
        Assertions.assertThat(Cents.ofWholeUnits(25L)).isEqualTo(2_500L);
        Assertions.assertThat(Cents.ofWholeUnits(0L)).isZero();
        Assertions.assertThat(Cents.ofWholeUnits(-4L)).isZero();
    }

    @Test
    @DisplayName("the command and the charge dialog refuse the same fine, and it is well inside what a long holds")
    void bothWaysOfFilingAFineShareOneBound() {
        Assertions.assertThat(Cents.MAX_FINE_WHOLE_UNITS).isLessThan(Cents.MAX_WHOLE_UNITS);
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents(String.valueOf(Cents.MAX_FINE_WHOLE_UNITS)))
                .isEqualTo(new Parsed.Ok<>(Cents.ofWholeUnits(Cents.MAX_FINE_WHOLE_UNITS)));
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents(String.valueOf(Cents.MAX_FINE_WHOLE_UNITS + 1L)))
                .isInstanceOf(Parsed.Refused.class);
    }
}
