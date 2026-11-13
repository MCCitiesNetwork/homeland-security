package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What a player types into a time box or a fine box, and what the form reads from it.
 */
class TypedAmountsTest {

    @Test
    void readsMinutesHoursAndDays() {
        assertThat(TypedAmounts.duration("30m")).isEqualTo(new Parsed.Ok<>(Duration.ofMinutes(30)));
        assertThat(TypedAmounts.duration("2h")).isEqualTo(new Parsed.Ok<>(Duration.ofHours(2)));
        assertThat(TypedAmounts.duration("1d")).isEqualTo(new Parsed.Ok<>(Duration.ofDays(1)));
    }

    @Test
    void ignoresSpacesAroundADuration() {
        assertThat(TypedAmounts.duration(" 15m ")).isEqualTo(new Parsed.Ok<>(Duration.ofMinutes(15)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"thirty", "", "   ", "0m"})
    void refusesADurationItCannotReadOrThatIsZero(String typed) {
        assertThat(TypedAmounts.duration(typed)).isEqualTo(new Parsed.Refused<Duration>(typed));
    }

    @Test
    void readsWholeDollarsWithOrWithoutTheSign() {
        assertThat(TypedAmounts.wholeDollarsAsCents("420")).isEqualTo(new Parsed.Ok<>(42_000L));
        assertThat(TypedAmounts.wholeDollarsAsCents("$420")).isEqualTo(new Parsed.Ok<>(42_000L));
    }

    @Test
    void readsTheLargestFine() {
        assertThat(TypedAmounts.wholeDollarsAsCents("1000000")).isEqualTo(new Parsed.Ok<>(100_000_000L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"99.50", "-5", "1000001", "", "$", "ten", "99999999999999999999"})
    void refusesCentsNegativesAndFinesOverTheLimit(String typed) {
        assertThat(TypedAmounts.wholeDollarsAsCents(typed)).isEqualTo(new Parsed.Refused<Long>(typed));
    }

    @Test
    void readsAWholeNumberIncludingZero() {
        assertThat(TypedAmounts.wholeNumber("0")).isEqualTo(new Parsed.Ok<>(0));
        assertThat(TypedAmounts.wholeNumber(" 42 ")).isEqualTo(new Parsed.Ok<>(42));
        assertThat(TypedAmounts.wholeNumber("999999999")).isEqualTo(new Parsed.Ok<>(999_999_999));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "+5", "2.5", "", "   ", "ten", "1000000000", "1 000", "５"})
    void refusesANegativeAFractionAndANumberTooLong(String typed) {
        assertThat(TypedAmounts.wholeNumber(typed)).isEqualTo(new Parsed.Refused<Integer>(typed));
    }
}
