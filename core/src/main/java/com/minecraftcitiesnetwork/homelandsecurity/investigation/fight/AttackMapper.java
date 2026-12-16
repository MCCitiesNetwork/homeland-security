package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The {@code Attack} table.
 */
public interface AttackMapper {

    /** Written once; an attack already stored is left as it is. */
    void insertIfAbsent(@NotNull AttackEntity entity);

    /**
     * Every attack of the cases in scope, in one query, each case's in the order they were dealt.
     * The build sorts them by time and keeps this order inside a second. A row with no order, from
     * before it was stored, comes first and in no order that means anything.
     */
    @NotNull List<AttackEntity> selectIn(@NotNull CaseScope scope);

    @NotNull Optional<AttackEntity> selectById(@NotNull UUID id);
}
