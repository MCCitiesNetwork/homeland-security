package net.democracycraft.homelandSecurity.internal.data.config.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How much sentence one mined block buys off.
 * <p>
 * The parsing here moved to plugin-infrastructure's {@code DurationParserUtil} - the network's
 * shared grammar - from a hand-rolled pattern that understood a single {@code s}, {@code m} or
 * {@code h} segment and multiplied without checking for overflow.
 * <p>
 * These are the cases that had to keep working across that swap. The whole config class cannot be
 * built without a Bukkit registry, because it resolves {@code Material} names in its constructor, so
 * the parsing is reached directly.
 */
class JailMineDurationTest {

    private static final ComponentLogger LOGGER = ComponentLogger.logger("JailMineDurationTest");

    private static long millis(String raw) {
        return JailMineConfig.parseDurationMillis(raw, LOGGER, 1).orElse(-1L);
    }

    @Test
    @DisplayName("the units the old parser understood still work")
    void theOldUnitsStillWork() {
        assertThat(millis("30s")).isEqualTo(TimeUnit.SECONDS.toMillis(30));
        assertThat(millis("5m")).isEqualTo(TimeUnit.MINUTES.toMillis(5));
        assertThat(millis("1h")).isEqualTo(TimeUnit.HOURS.toMillis(1));
    }

    @Test
    void theShippedConfigValuesStillParse() {
        // game-config/jail-mine-config.yml, as shipped.
        assertThat(millis("1s")).isEqualTo(1_000L);
        assertThat(millis("3s")).isEqualTo(3_000L);
        assertThat(millis("12s")).isEqualTo(12_000L);
    }

    @Test
    @DisplayName("case does not matter, as it did not before")
    void caseDoesNotMatter() {
        assertThat(millis("30S")).isEqualTo(TimeUnit.SECONDS.toMillis(30));
        assertThat(millis("1H")).isEqualTo(TimeUnit.HOURS.toMillis(1));
    }

    @Test
    @DisplayName("a bare number is refused, not read as seconds")
    void aBareNumberIsRefused() {
        // The old parser warned and read it as seconds, so a config could stay wrong indefinitely
        // while still working and nobody had reason to fix it. The unit is the whole difference
        // between a block worth thirty seconds and one worth thirty hours.
        assertThat(millis("30")).isEqualTo(-1L);
    }

    @Test
    @DisplayName("refusing one entry leaves the others alone")
    void refusingOneEntryLeavesTheOthersAlone() {
        // The block and time lists are length-checked before any parsing, so a refused entry costs
        // that one block its reduction rather than disabling the mine.
        assertThat(millis("30")).isEqualTo(-1L);
        assertThat(millis("30s")).isEqualTo(TimeUnit.SECONDS.toMillis(30));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "abc", "30x", "-5m", "1.5h", "30 s", "30", "0"})
    @DisplayName("an unusable entry is skipped, never guessed at")
    void anUnusableEntryIsSkipped(String raw) {
        assertThat(millis(raw)).isEqualTo(-1L);
    }

    @Test
    void nullIsSkipped() {
        assertThat(millis(null)).isEqualTo(-1L);
    }

    @Test
    @DisplayName("combined segments now work")
    void combinedSegmentsNowWork() {
        // New. The old pattern matched one segment only, so "1h30m" was skipped entirely.
        assertThat(millis("1h30m"))
                .isEqualTo(TimeUnit.HOURS.toMillis(1) + TimeUnit.MINUTES.toMillis(30));
    }

    @Test
    @DisplayName("days and weeks now work")
    void daysAndWeeksNowWork() {
        assertThat(millis("2d")).isEqualTo(TimeUnit.DAYS.toMillis(2));
        assertThat(millis("1w")).isEqualTo(TimeUnit.DAYS.toMillis(7));
        assertThat(millis("90min")).isEqualTo(TimeUnit.MINUTES.toMillis(90));
    }

    @Test
    @DisplayName("an absurd number is refused instead of wrapping round")
    void anAbsurdNumberIsRefused() {
        // The old parser multiplied in plain long arithmetic, so a large enough number wrapped and
        // bought a prisoner a nonsensical amount of time off their sentence. There is now a cap.
        assertThat(millis("999999999999999999w")).isEqualTo(-1L);
        assertThat(millis("99999999d")).as("beyond the thousand-year sanity bound").isEqualTo(-1L);
    }

    @Test
    void zeroIsRefused() {
        assertThat(millis("0s")).isEqualTo(-1L);
    }
}
