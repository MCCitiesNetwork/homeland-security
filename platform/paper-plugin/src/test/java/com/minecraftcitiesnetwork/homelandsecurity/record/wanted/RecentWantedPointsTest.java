package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * What {@code %hs_wanted_points_last_<days>%} counts: every point filed in the window, served or still
 * owed, less any taken back by name.
 */
class RecentWantedPointsTest {

    private static final long NOW = 1_780_000_000_000L;
    private static final long DAY = 86_400_000L;

    private static WantedLevelHistoryEntryDto entry(int from, int to, long at) {
        return WantedLevelHistoryEntryDto.builder(Players.BOB, from, to).changedAt(at).build();
    }

    @Test
    @DisplayName("adds up every point filed inside the window, whether served or still owed")
    void countsWhatWasFiledInTheWindow() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                entry(0, 2, NOW - 40 * DAY),
                entry(2, 3, NOW - 20 * DAY),
                entry(3, 0, NOW - 15 * DAY),
                entry(0, 4, NOW - DAY));

        Assertions.assertThat(RecentWantedPoints.filedSince(history, NOW - 30 * DAY)).isEqualTo(5);
    }

    @Test
    @DisplayName("a point filed exactly at the start of the window counts, one just before it does not")
    void theWindowStartsAtItsEdge() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                entry(0, 1, NOW - 30 * DAY),
                entry(1, 3, NOW - 30 * DAY - 1));

        Assertions.assertThat(RecentWantedPoints.filedSince(history, NOW - 30 * DAY)).isEqualTo(1);
    }

    @Test
    @DisplayName("a point taken back by name does not count")
    void aRemovedPointDoesNotCount() {
        UUID charge = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
        List<WantedLevelHistoryEntryDto> history = List.of(
                WantedLevelHistoryEntryDto.builder(Players.BOB, 0, 2).changeUuid(charge).changedAt(NOW - 5 * DAY).build(),
                entry(2, 3, NOW - 4 * DAY),
                WantedLevelHistoryEntryDto.builder(Players.BOB, 3, 1).removes(charge).changedAt(NOW - 3 * DAY).build());

        Assertions.assertThat(RecentWantedPoints.filedSince(history, NOW - 30 * DAY)).isEqualTo(1);
    }

    @Test
    @DisplayName("the days are a whole number above zero, and anything else is no placeholder")
    void readsTheDays() {
        Assertions.assertThat(RecentWantedPoints.days("30")).isEqualTo(OptionalInt.of(30));
        Assertions.assertThat(RecentWantedPoints.days("1")).isEqualTo(OptionalInt.of(1));
        Assertions.assertThat(RecentWantedPoints.days("0")).isEmpty();
        Assertions.assertThat(RecentWantedPoints.days("-3")).isEmpty();
        Assertions.assertThat(RecentWantedPoints.days("+3")).isEmpty();
        Assertions.assertThat(RecentWantedPoints.days("")).isEmpty();
        Assertions.assertThat(RecentWantedPoints.days("30d")).isEmpty();
        Assertions.assertThat(RecentWantedPoints.days("99999999999")).isEmpty();
    }
}
