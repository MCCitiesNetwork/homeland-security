package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code fights}: the span of the fight a case was opened from, one per case.
 */
public record FightRow(
        @NotNull UUID investigationUuid,
        @NotNull UUID fightUniqueIdentifier,
        long fightStartEpochMs,
        long fightEndEpochMs
) {
}
