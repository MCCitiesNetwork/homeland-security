package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.PoliceRecordDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for police records.
 */
public record PoliceRecordDtoImp(
        @NotNull UUID ownerUniqueIdentifier,
        long createdAtEpochMs
) implements PoliceRecordDto {

    public PoliceRecordDtoImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs
    ) {
        this.ownerUniqueIdentifier = Objects.requireNonNull(ownerUniqueIdentifier, "ownerUniqueIdentifier");
        this.createdAtEpochMs = createdAtEpochMs;
    }

}

