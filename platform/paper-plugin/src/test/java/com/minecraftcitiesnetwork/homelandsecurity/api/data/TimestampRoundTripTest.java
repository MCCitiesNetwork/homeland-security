package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.assertj.core.api.Assertions;
import org.assertj.core.data.Offset;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.TimeZone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The two-line test that would have caught the 1970 bug.
 * <p>
 * {@code DateDto} is {@code (day, month, year)} and {@code TimeDto} is
 * {@code (hour, minute, second)}. Both were filled in the wrong order. Because every argument is an
 * {@code int}, the compiler had nothing to say. The date became impossible, {@code toEpochMilliUtc}
 * swallowed the exception and returned zero, and every timestamp read back out of the database came
 * back as the epoch.
 */
class TimestampRoundTripTest {

    @ParameterizedTest
    @ValueSource(longs = {
            0L,
            1_735_689_600_000L,   // 2025-01-01
            1_709_164_800_000L,   // 2024-02-29, a leap day
            1_735_689_599_000L,   // 2024-12-31 23:59:59
            -86_400_000L          // before the epoch
    })
    @DisplayName("an epoch survives the round trip to the second")
    void epochRoundTripsToTheSecond(long epochMilli) {
        long expected = epochMilli - Math.floorMod(epochMilli, 1000L);

        Assertions.assertThat(TimestampDto.of(epochMilli).toEpochMilliUtc()).isEqualTo(expected);
    }

    @Test
    @DisplayName("date fields are not transposed")
    void dateFieldsAreNotTransposed() {
        // 2024-03-05. Day, month and year are all distinct and all small enough to be mistaken for
        // one another, which is exactly why the original swap went unnoticed.
        long epochMilli = Instant.parse("2024-03-05T00:00:00Z").toEpochMilli();

        DateDto date = TimestampDto.of(epochMilli).date();

        Assertions.assertThat(date.day()).as("day").isEqualTo(5);
        Assertions.assertThat(date.month()).as("month").isEqualTo(3);
        Assertions.assertThat(date.year()).as("year").isEqualTo(2024);
    }

    @Test
    @DisplayName("time fields are not transposed")
    void timeFieldsAreNotTransposed() {
        long epochMilli = Instant.parse("2024-03-05T13:07:41Z").toEpochMilli();

        TimeDto time = TimestampDto.of(epochMilli).time();

        Assertions.assertThat(time.hour()).as("hour").isEqualTo(13);
        Assertions.assertThat(time.minute()).as("minute").isEqualTo(7);
        Assertions.assertThat(time.second()).as("second").isEqualTo(41);
    }

    @Test
    void randomEpochsRoundTrip() {
        Random random = new Random(20240305L);
        long fiftyYearsMs = 50L * 365 * 24 * 60 * 60 * 1000;

        for (int attempt = 0; attempt < 100_000; attempt++) {
            long epochMilli = (long) (random.nextDouble() * fiftyYearsMs);
            long expected = epochMilli - Math.floorMod(epochMilli, 1000L);

            Assertions.assertThat(TimestampDto.of(epochMilli).toEpochMilliUtc())
                    .as("epoch %d", epochMilli)
                    .isEqualTo(expected);
        }
    }

    @Test
    @DisplayName("TimeDto.now reads as a wall clock")
    void timeNowIsAWallClock() {
        // The transposed version stored minute*3600 + second*60 + hour, so consecutive hits came out
        // a stored minute apart and an hour-long brawl read as five hours.
        LocalTime before = LocalTime.now();
        TimeDto now = TimeDto.now();
        LocalTime after = LocalTime.now();

        Assertions.assertThat(now.hour()).isBetween(0, 23);
        Assertions.assertThat(now.minute()).isBetween(0, 59);
        Assertions.assertThat(now.second()).isBetween(0, 59);
        Assertions.assertThat(now.hour()).isBetween(before.getHour(), after.getHour());
    }

    @Test
    @DisplayName("now() reads local wall-clock fields as if they were UTC")
    void nowReadsLocalFieldsAsUtc() {
        // Characterization. DateDto.now()/TimeDto.now() take Calendar fields in the default zone,
        // and toEpochMilliUtc then interprets them as UTC. Under -Duser.timezone=UTC, which the
        // build pins, the two agree. This test states that the agreement depends on the pinning, so
        // that removing it is a visible change rather than a mystery about idle fights.
        Assertions.assertThat(TimeZone.getDefault().getRawOffset())
                .as("the build pins -Duser.timezone=UTC; without it TimestampDto.now() is skewed by "
                        + "the local offset, which once made every fight look hours idle")
                .isZero();

        long fromNow = TimestampDto.now().toEpochMilliUtc();
        long fromClock = Instant.now().atOffset(ZoneOffset.UTC).toInstant().toEpochMilli();

        Assertions.assertThat(fromNow).isCloseTo(fromClock, Offset.offset(5_000L));
    }
}
