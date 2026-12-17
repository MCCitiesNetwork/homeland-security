package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * The wanted points a player was given in a recent window, as {@code %hs_wanted_points_last_<days>%}
 * shows them: every point filed in it, whether served or still owed, less any taken back by name. A
 * voided point is not counted either, since voiding takes it off the record.
 */
public final class RecentWantedPoints {

    /** Most characters the days may have: nine digits always fit an {@code int}. */
    private static final int LONGEST_DAYS = 9;

    private RecentWantedPoints() {
    }

    /**
     * The points filed at or after {@code sinceEpochMs}, less the ones a later entry took back by name.
     *
     * @param history      every wanted change on the record, in any order
     * @param sinceEpochMs the start of the window
     * @return the points filed in the window
     */
    public static int filedSince(@NotNull Collection<WantedLevelHistoryEntryDto> history, long sinceEpochMs) {
        Set<UUID> removed = new HashSet<>();
        for (WantedLevelHistoryEntryDto entry : history) {
            entry.removesChangeUuid().ifPresent(removed::add);
        }
        int points = 0;
        for (WantedLevelHistoryEntryDto entry : history) {
            if (entry.isCharge() && entry.changedAtEpochMs() >= sinceEpochMs && !removed.contains(entry.changeUuid())) {
                points += entry.newWantedLevel() - entry.previousWantedLevel();
            }
        }
        return points;
    }

    /**
     * The window a placeholder names, in days.
     *
     * @param typed what follows {@code wanted_points_last_}
     * @return the days, or empty for anything but a whole number above zero written in digits alone
     */
    public static @NotNull OptionalInt days(@NotNull String typed) {
        if (typed.isEmpty() || typed.length() > LONGEST_DAYS || !typed.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return OptionalInt.empty();
        }
        int days = Integer.parseInt(typed);
        return days > 0 ? OptionalInt.of(days) : OptionalInt.empty();
    }
}
