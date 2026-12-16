package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code ItemClue} table.
 */
public interface ItemClueMapper {

    /** Written once; a clue already stored is left as it is. */
    void insertIfAbsent(@NotNull ItemClueEntity entity);

    /** Every item clue of the cases in scope, in one query. */
    @NotNull List<ItemClueEntity> selectIn(@NotNull CaseScope scope);
}
