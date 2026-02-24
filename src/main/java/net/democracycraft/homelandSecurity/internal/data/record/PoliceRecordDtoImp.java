package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.PoliceRecordDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for police records.
 */
public record PoliceRecordDtoImp(
        UUID ownerUniqueIdentifier,
        long createdAtEpochMs
) implements PoliceRecordDto {

    public PoliceRecordDtoImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs
    ) {
        this.ownerUniqueIdentifier = Objects.requireNonNull(ownerUniqueIdentifier, "ownerUniqueIdentifier");
        this.createdAtEpochMs = createdAtEpochMs;
    }

    @Override
    public @NotNull UUID ownerUniqueIdentifier() {
        return ownerUniqueIdentifier;
    }

    @Override
    public long createdAtEpochMs() {
        return createdAtEpochMs;
    }
}

