package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code PlayerKillPair}: how many times one player has killed one specific victim,
 * with the decay checkpoint the count is advanced from. This is the sentence model: the row plus
 * elapsed time is the exact current count at any instant. One kill falls off the count every
 * configured period, and a row that reaches zero is deleted.
 */
public record PlayerKillPairEntity(
        @NotNull UUID pairUuid,
        @NotNull UUID killerUniqueIdentifier,
        @NotNull UUID victimUniqueIdentifier,
        int killCount,
        long lastDecayAtEpochMs
) {
}
