package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.PlayerRecordDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.PlayerRecord;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base implementation for player records.
 */
public abstract class PlayerRecordImp implements PlayerRecord {

    protected final UUID ownerUniqueIdentifier;
    protected final long createdAtEpochMs;
    protected final InvestigationManager investigationManager;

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
    public @NotNull UUID getOwnerUniqueIdentifier() {
        return ownerUniqueIdentifier;
    }

    @Override
    public long getCreatedAtEpochMs() {
        return createdAtEpochMs;
    }

    @Override
    public abstract @NotNull PlayerRecordDto toDto();
}

