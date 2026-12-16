package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code CriminalRecord}: a player's wanted level. The cases they are involved in are
 * worked out from the investigations, not stored here.
 */
public record CriminalRecordEntity(
        @NotNull UUID playerUniqueIdentifier,
        int wantedLevel,
        long createdAtEpochMs
) {
}
