package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code player_kill_pairs}: how many times one player has killed one specific victim,
 * with the decay checkpoint the count is advanced from. This is the sentence model: the row plus
 * elapsed time is the exact current count at any instant. One kill falls off the count every
 * configured period, and a row that reaches zero is deleted.
 */
public record PlayerKillPairRow(
        @NotNull UUID pairUuid,
        @NotNull UUID killerUniqueIdentifier,
        @NotNull UUID victimUniqueIdentifier,
        int killCount,
        long lastDecayAtEpochMs
) {
}
