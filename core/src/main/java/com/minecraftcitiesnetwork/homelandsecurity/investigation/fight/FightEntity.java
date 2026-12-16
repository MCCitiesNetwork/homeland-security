package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code Fight}: the span of the fight a case was opened from, one per case.
 */
public record FightEntity(
        @NotNull UUID investigationUuid,
        @NotNull UUID fightUniqueIdentifier,
        long fightStartEpochMs,
        long fightEndEpochMs
) {
}
