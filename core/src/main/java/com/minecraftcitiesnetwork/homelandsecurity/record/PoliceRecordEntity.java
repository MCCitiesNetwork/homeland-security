package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code PoliceRecord}. The cases an officer completed are worked out from the
 * investigations, not stored here.
 */
public record PoliceRecordEntity(
        @NotNull UUID playerUniqueIdentifier,
        long createdAtEpochMs
) {
}
