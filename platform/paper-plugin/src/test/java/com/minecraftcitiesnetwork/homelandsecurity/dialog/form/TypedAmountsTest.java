package com.minecraftcitiesnetwork.homelandsecurity.dialog.form;

import org.assertj.core.api.Assertions;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What a player types into a time box or a fine box, and what the form reads from it.
 */
class TypedAmountsTest {

    @Test
    void readsMinutesHoursAndDays() {
        Assertions.assertThat(TypedAmounts.duration("30m")).isEqualTo(new Parsed.Ok<>(Duration.ofMinutes(30)));
        Assertions.assertThat(TypedAmounts.duration("2h")).isEqualTo(new Parsed.Ok<>(Duration.ofHours(2)));
        Assertions.assertThat(TypedAmounts.duration("1d")).isEqualTo(new Parsed.Ok<>(Duration.ofDays(1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "00", "0m", "0h", "0d", " 0M ", "0h 0m", "0d0h0m0s", "0min"})
    void readsAWrittenZeroAsZero(String typed) {
        Assertions.assertThat(TypedAmounts.readsAsZero(typed)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "1m", "0h 1m", "0m1", "0.5h", "0x", "0 minutes", "-0m", "m", "thirty"})
    void doesNotReadAnythingElseAsZero(String typed) {
        Assertions.assertThat(TypedAmounts.readsAsZero(typed)).isFalse();
    }

    @Test
    void ignoresSpacesAroundADuration() {
        Assertions.assertThat(TypedAmounts.duration(" 15m ")).isEqualTo(new Parsed.Ok<>(Duration.ofMinutes(15)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"thirty", "", "   ", "0m"})
    void refusesADurationItCannotReadOrThatIsZero(String typed) {
        Assertions.assertThat(TypedAmounts.duration(typed)).isEqualTo(new Parsed.Refused<Duration>(typed));
    }

    @Test
    void readsWholeDollarsWithOrWithoutTheSign() {
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents("420")).isEqualTo(new Parsed.Ok<>(42_000L));
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents("$420")).isEqualTo(new Parsed.Ok<>(42_000L));
    }

    @Test
    void readsTheLargestFine() {
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents("1000000")).isEqualTo(new Parsed.Ok<>(100_000_000L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"99.50", "-5", "1000001", "", "$", "ten", "99999999999999999999"})
    void refusesCentsNegativesAndFinesOverTheLimit(String typed) {
        Assertions.assertThat(TypedAmounts.wholeDollarsAsCents(typed)).isEqualTo(new Parsed.Refused<Long>(typed));
    }

    @Test
    void readsAWholeNumberIncludingZero() {
        Assertions.assertThat(TypedAmounts.wholeNumber("0")).isEqualTo(new Parsed.Ok<>(0));
        Assertions.assertThat(TypedAmounts.wholeNumber(" 42 ")).isEqualTo(new Parsed.Ok<>(42));
        Assertions.assertThat(TypedAmounts.wholeNumber("999999999")).isEqualTo(new Parsed.Ok<>(999_999_999));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "+5", "2.5", "", "   ", "ten", "1000000000", "1 000", "５"})
    void refusesANegativeAFractionAndANumberTooLong(String typed) {
        Assertions.assertThat(TypedAmounts.wholeNumber(typed)).isEqualTo(new Parsed.Refused<Integer>(typed));
    }

    @Test
    @DisplayName("a jail time is a length of up to the longest allowed, and any length where there is no limit")
    void aJailTimeIsCapped() {
        Duration longest = Duration.ofHours(72);
        Assertions.assertThat(TypedAmounts.jailTime("72h", longest)).isEqualTo(new Parsed.Ok<>(Duration.ofHours(72)));
        Assertions.assertThat(TypedAmounts.jailTime("3d", longest)).isEqualTo(new Parsed.Ok<>(Duration.ofDays(3)));
        Assertions.assertThat(TypedAmounts.jailTime("73h", longest)).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(TypedAmounts.jailTime("99999d", longest)).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(TypedAmounts.jailTime("soon", longest)).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(LongestJailTime.upTo(longest).read("73h")).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(LongestJailTime.upTo(longest).read("72h")).isEqualTo(new Parsed.Ok<>(Duration.ofHours(72)));
        Assertions.assertThat(LongestJailTime.NONE.read("99999d")).isEqualTo(new Parsed.Ok<>(Duration.ofDays(99999)));
        Assertions.assertThat(LongestJailTime.NONE.read("soon")).isInstanceOf(Parsed.Refused.class);
    }

    @Test
    @DisplayName("no longest jail time is no limit, never a limit of nothing")
    void aLimitOfNothingIsRefused() {
        Assertions.assertThatThrownBy(() -> LongestJailTime.upTo(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThat(TypedAmounts.jailTime("1m", Duration.ZERO))
                .as("a limit of nothing takes nothing; it is never read as no limit")
                .isInstanceOf(Parsed.Refused.class);
    }
}
