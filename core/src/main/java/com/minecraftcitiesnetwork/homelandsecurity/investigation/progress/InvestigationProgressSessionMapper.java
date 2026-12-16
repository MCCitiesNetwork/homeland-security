package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code InvestigationProgressSession}.
 */
public interface InvestigationProgressSessionMapper {

    /** Writes the session in one statement, replacing every column of one already stored. */
    void upsert(@NotNull InvestigationProgressSessionEntity entity);

    @NotNull Optional<InvestigationProgressSessionEntity> select(@NotNull UUID session);

    @NotNull List<InvestigationProgressSessionEntity> selectByInvestigation(@NotNull UUID investigation);

    /** Every session of these cases, at most {@code SqlChunks.SIZE} of them per call. */
    @NotNull List<InvestigationProgressSessionEntity> selectByInvestigations(
            @NotNull Collection<UUID> investigations);

    /**
     * {@link #selectByInvestigations} without the sessions that have ended: a status of exactly
     * {@code COMPLETED}, {@code CANCELLED} or {@code TIMED_OUT}. Compared as bytes, so a status
     * differing from those only in case or trailing spaces stays in, as the manager would keep it.
     */
    @NotNull List<InvestigationProgressSessionEntity> selectActiveByInvestigations(
            @NotNull Collection<UUID> investigations);

    int delete(@NotNull UUID session);

    int deleteByInvestigation(@NotNull UUID investigation);
}
