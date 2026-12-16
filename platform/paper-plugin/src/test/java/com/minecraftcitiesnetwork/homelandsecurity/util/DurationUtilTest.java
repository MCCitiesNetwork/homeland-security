package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * How a duration is shown to a player.
 * <p>
 * Parsing one is not here any more: it goes through plugin-infrastructure's
 * {@code DurationParserUtil}, the network's shared grammar. This is only the other direction, which
 * that library has no equivalent for.
 */
class DurationUtilTest {

    @Test
    void formatsDroppingLeadingZeroUnits() {
        Assertions.assertThat(DurationUtil.format(TimeUnit.SECONDS.toMillis(45))).isEqualTo("45s");
        Assertions.assertThat(DurationUtil.format(TimeUnit.MINUTES.toMillis(5))).isEqualTo("5m 0s");
        Assertions.assertThat(DurationUtil.format(
                TimeUnit.HOURS.toMillis(1) + TimeUnit.MINUTES.toMillis(23) + TimeUnit.SECONDS.toMillis(45)))
                .isEqualTo("1h 23m 45s");
    }

    @Test
    void clockWritesMinutesAndSeconds() {
        Assertions.assertThat(DurationUtil.clock(307)).isEqualTo("05:07");
        Assertions.assertThat(DurationUtil.clock(3725)).isEqualTo("62:05");
        Assertions.assertThat(DurationUtil.clock(-3)).isEqualTo("00:00");
    }

    @Test
    void formatsNegativeAsZero() {
        Assertions.assertThat(DurationUtil.format(-5000)).isEqualTo("0s");
    }

    @Test
    @DisplayName("what format writes, the shared parser reads back")
    void formatAndTheSharedParserAgree() {
        // The two live in different libraries now, so nothing but this keeps them speaking the same
        // language. A formatted duration a player is shown has to be one they can type back.
        long original = TimeUnit.HOURS.toMillis(2) + TimeUnit.MINUTES.toMillis(7) + TimeUnit.SECONDS.toMillis(3);

        String shown = DurationUtil.format(original);

        Assertions.assertThat(DurationParserUtil.parse(shown.replace(" ", "")).toMillis()).isEqualTo(original);
    }
}
