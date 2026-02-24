package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.CriminalRecordDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for criminal records.
 */
public record CriminalRecordDtoImp(
        UUID ownerUniqueIdentifier,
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

    @Override
    public @NotNull UUID ownerUniqueIdentifier() {
        return ownerUniqueIdentifier;
    }

    @Override
    public long createdAtEpochMs() {
        return createdAtEpochMs;
    }

    @Override
    public int wantedLevel() {
        return wantedLevel;
    }
}

