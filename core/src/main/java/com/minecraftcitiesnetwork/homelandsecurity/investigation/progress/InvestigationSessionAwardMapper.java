package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code InvestigationSessionAward}. Every award is written under a fresh id, so it is only ever
 * inserted.
 */
public interface InvestigationSessionAwardMapper {

    void insert(@NotNull InvestigationSessionAwardEntity entity);

    @NotNull List<InvestigationSessionAwardEntity> selectBySession(@NotNull UUID session);

    int deleteBySession(@NotNull UUID session);

    /** Deletes the awards of every session of the case. */
    int deleteByInvestigation(@NotNull UUID investigation);
}
