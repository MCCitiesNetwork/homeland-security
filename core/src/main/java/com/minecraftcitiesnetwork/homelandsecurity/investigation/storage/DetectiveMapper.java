package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

/**
 * The {@code InvestigationDetective} table.
 */
public interface DetectiveMapper {

    void insert(@NotNull DetectiveEntity entity);

    @NotNull List<DetectiveEntity> selectByInvestigation(@NotNull UUID investigation);

    /** Every assignment of the cases in scope, in one query. */
    @NotNull List<DetectiveEntity> selectIn(@NotNull CaseScope scope);

    void updateProgress(@NotNull UUID assignment, int progress);

    void deleteByAssignment(@NotNull UUID assignment);
}
