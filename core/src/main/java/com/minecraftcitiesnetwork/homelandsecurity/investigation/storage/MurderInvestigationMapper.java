package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

/**
 * The {@code MurderInvestigation} table. The name has a hyphen, so it is always quoted.
 */
public interface MurderInvestigationMapper {

    /** Written once when the case is first saved; a row already stored is left as it is. */
    void insertIfAbsent(@NotNull MurderInvestigationEntity entity);

    /** Every row of the cases in scope, in one query. */
    @NotNull List<MurderInvestigationEntity> selectIn(@NotNull CaseScope scope);
}
