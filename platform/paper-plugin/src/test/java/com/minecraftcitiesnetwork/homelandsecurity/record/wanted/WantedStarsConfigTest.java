package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Wanted stars are shown on the scoreboard, the tab list and every nametag, several times a second.
 * <p>
 * The invariant worth pinning is implicit and load-bearing: {@code starsFor} is used directly as an
 * index into an array sized from the same two getters, so the clamp and the array size have to agree
 * or every player's nametag throws.
 */
class WantedStarsConfigTest {

    private static WantedStarsConfig config(int pointsPerStar, int maximumStars) {
        return new WantedStarsConfig(true, pointsPerStar, maximumStars, "<red>*", "<gray>-");
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "1, 1",
            "2, 1",
            "3, 2",
            "4, 2",
            "9, 5",
            "100, 5"
    })
    @DisplayName("stars round up and cap at the maximum")
    void starsRoundUpAndCap(int points, int expectedStars) {
        Assertions.assertThat(config(2, 5).starsFor(points)).isEqualTo(expectedStars);
    }

    @Test
    void negativePointsAreNoStars() {
        Assertions.assertThat(config(2, 5).starsFor(-1)).isZero();
    }

    @Test
    void anEnormousWantedLevelStillCapsAtTheMaximum() {
        Assertions.assertThat(config(2, 5).starsFor(Integer.MAX_VALUE)).isEqualTo(5);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, 7, Integer.MAX_VALUE})
    @DisplayName("rendering never falls off the end of the table")
    void renderingNeverThrows(int points) {
        // render() indexes renderedByStarCount[starsFor(points)]. The clamp inside starsFor and the
        // size of that array are derived separately from the same two getters, so this is the
        // assertion that keeps them in step.
        Assertions.assertThatCode(() -> config(2, 5).render(points)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    @DisplayName("a non-positive config value falls back instead of dividing by zero")
    void nonPositiveConfigFallsBack(int broken) {
        Assertions.assertThatCode(() -> {
            WantedStarsConfig config = config(broken, broken);
            config.starsFor(5);
            config.render(5);
        }).doesNotThrowAnyException();
    }

    @Test
    void disabledRendersNothing() {
        WantedStarsConfig disabled = new WantedStarsConfig(false, 2, 5, "<red>*", "<gray>-");

        Assertions.assertThat(disabled.render(4)).isEmpty();
    }

    @Test
    @DisplayName("the rendered value carries no MiniMessage tags")
    void renderedValueIsNotMiniMessage() {
        // A placeholder's value is a plain string, and the scoreboard and nametag plugins that read
        // one understand legacy section codes. A MiniMessage tag would arrive on screen as its own
        // source text.
        Assertions.assertThat(config(2, 5).render(4)).doesNotContain("<red>").doesNotContain("<gray>");
    }
}
