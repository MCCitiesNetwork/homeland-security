package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecord;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base implementation for player records.
 */
public abstract class PlayerRecordImp implements PlayerRecord {

    protected final @NotNull UUID ownerUniqueIdentifier;
    protected final long createdAtEpochMs;
    protected final @NotNull InvestigationManager investigationManager;

    protected PlayerRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            @NotNull InvestigationManager investigationManager
    ) {
        this.ownerUniqueIdentifier = Objects.requireNonNull(ownerUniqueIdentifier, "ownerUniqueIdentifier");
        this.createdAtEpochMs = createdAtEpochMs;
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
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
    public abstract @NotNull PlayerRecordDto toDto();
}

