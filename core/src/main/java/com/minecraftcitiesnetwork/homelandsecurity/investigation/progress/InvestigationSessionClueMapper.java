package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * {@code InvestigationSessionClue}. Every entry is written under a fresh id, so it is never updated:
 * it is inserted, and deleted when the clue it records is no longer the session's.
 */
public interface InvestigationSessionClueMapper {

    void insert(@NotNull InvestigationSessionClueEntity entity);

    @NotNull List<InvestigationSessionClueEntity> selectBySession(@NotNull UUID session);

    /** Every entry of these sessions, at most {@code SqlChunks.SIZE} of them per call. */
    @NotNull List<InvestigationSessionClueEntity> selectBySessions(@NotNull Collection<UUID> sessions);

    /**
     * Whether the session already has this clue under this discovery type. The type is compared
     * as bytes, as the stored value always was compared to it.
     */
    boolean exists(@NotNull UUID session,
                   @NotNull UUID clue,
                   @NotNull String type);

    int deleteBySession(@NotNull UUID session);

    /** Deletes one entry, by its own id. */
    int deleteEntry(@NotNull UUID entry);

    /** Deletes the entries of every session of the case. */
    int deleteByInvestigation(@NotNull UUID investigation);
}
