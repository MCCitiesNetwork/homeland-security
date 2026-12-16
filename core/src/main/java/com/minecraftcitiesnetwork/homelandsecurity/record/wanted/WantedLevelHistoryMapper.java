package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * {@code WantedLevelHistory}. Rows come back in the order the engine returns them, as they always
 * have: nothing here sorts.
 */
public interface WantedLevelHistoryMapper {

    /** Writes the entry, replacing every column of one already stored under its id. */
    void upsert(@NotNull WantedLevelHistoryEntity entity);

    @NotNull List<WantedLevelHistoryEntity> selectByCriminal(@NotNull UUID criminal);

    /** Every entry of these criminals, at most {@code SqlChunks.SIZE} of them per call. */
    @NotNull List<WantedLevelHistoryEntity> selectByCriminals(@NotNull Collection<UUID> criminals);

    @NotNull List<WantedLevelHistoryEntity> selectByInvestigation(@NotNull UUID investigation);

    /** Every entry filed under a case, of every case, in one query: for judging the cases again. */
    @NotNull List<WantedLevelHistoryEntity> selectFiledUnderCases();

    /**
     * Each distinct note that still names a victim by name: points filed by hand before the victim
     * was kept as an account. Empty once every one has been converted.
     */
    @NotNull List<String> selectVictimNotes();

    /**
     * Gives every point carrying this note the account it named, and leaves the name as it was
     * filed in its place, without the label: the form a point filed since is stored in. It is shown
     * when the account's name cannot be found. Returns the rows changed.
     */
    int fillVictim(@NotNull String note, @NotNull String name,
                   @NotNull UUID victim);

    /** Deletes these entries, at most {@code SqlChunks.SIZE} of them per call. */
    int deleteByChanges(@NotNull Collection<UUID> changes);
}
