package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The {@code StepInNotice} table.
 */
public interface StepInNoticeMapper {

    /** Written once; a notice already stored is left as it is. */
    void insertIfAbsent(@NotNull StepInNoticeEntity entity);

    /** Every notice of the cases in scope, in one query, each case's in the order they were given. */
    @NotNull List<StepInNoticeEntity> selectIn(@NotNull CaseScope scope);
}
