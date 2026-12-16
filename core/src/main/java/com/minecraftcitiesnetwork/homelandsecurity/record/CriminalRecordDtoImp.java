package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecordDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for criminal records.
 */
public record CriminalRecordDtoImp(
        @NotNull UUID ownerUniqueIdentifier,
        long createdAtEpochMs,
        int wantedLevel
) implements CriminalRecordDto {

    public CriminalRecordDtoImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            int wantedLevel
    ) {
        this.ownerUniqueIdentifier = Objects.requireNonNull(ownerUniqueIdentifier, "ownerUniqueIdentifier");
        this.createdAtEpochMs = createdAtEpochMs;
        this.wantedLevel = Math.max(0, wantedLevel);
    }

}

