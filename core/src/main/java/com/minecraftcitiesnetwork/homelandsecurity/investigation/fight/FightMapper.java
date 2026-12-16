package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code Fight} table.
 */
public interface FightMapper {

    /** Written once; a fight already stored is left as it is. */
    void insertIfAbsent(@NotNull FightEntity entity);

    /**
     * Every fight of the cases in scope, in one query, ordered by fight within a case. A case has
     * one fight; should it have two, the load keeps the first in this order.
     */
    @NotNull List<FightEntity> selectIn(@NotNull CaseScope scope);
}
