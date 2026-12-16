package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

/**
 * The {@code Investigation} table. Deleting a row cascades over every child table.
 */
public interface InvestigationMapper {

    /**
     * Inserts the case, or updates the one already stored. The creation time is written once and
     * never overwritten: a case is opened once, and a save carrying a wrong time must not move it.
     */
    void upsert(@NotNull InvestigationEntity entity);

    /** Every case in scope, in one query. */
    @NotNull List<InvestigationEntity> selectIn(@NotNull CaseScope scope);

    int deleteById(@NotNull UUID id);
}
