package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the jailing form's time box starts with, given the minutes the charges add up to.
 */
class JailTimeBoxTest {

    @ParameterizedTest
    @CsvSource({
            "45, 45m",
            "60, 1h",
            "90, 1h30m",
            "1440, 1d",
            "1530, 1d1h30m",
            "2881, 2d1m"
    })
    @DisplayName("writes the charged minutes as days, hours and minutes, leaving out zeroes")
    void writesTheChargedMinutes(long minutes, String expected) {
        assertThat(JailTimeBox.prefill(minutes)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -15L})
    @DisplayName("starts empty when the charges add up to nothing")
    void startsEmptyWithNothingToServe(long minutes) {
        assertThat(JailTimeBox.prefill(minutes)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = {1L, 59L, 61L, 1439L, 1441L, 10_079L, 43_201L})
    @DisplayName("the box reads back exactly the minutes it was filled with")
    void readsBackTheSameMinutes(long minutes) {
        assertThat(TypedAmounts.duration(JailTimeBox.prefill(minutes)))
                .isEqualTo(new Parsed.Ok<>(Duration.ofMinutes(minutes)));
    }
}
