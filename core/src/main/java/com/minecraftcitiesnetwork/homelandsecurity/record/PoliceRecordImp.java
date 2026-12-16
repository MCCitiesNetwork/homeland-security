package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.PoliceRecordDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PoliceRecord;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of a police record.
 * <p>
 * Completed investigations are derived from InvestigationManager at runtime.
 */
public class PoliceRecordImp extends PlayerRecordImp implements PoliceRecord {

    public PoliceRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            @NotNull InvestigationManager investigationManager
    ) {
        super(ownerUniqueIdentifier, createdAtEpochMs, investigationManager);
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> completedInvestigations() {
        return investigationManager.getInvestigationsByDetectiveUniqueIdentifier(ownerUniqueIdentifier)
                .stream()
                .filter(inv -> inv.status() == InvestigationStatus.SOLVED)
                .toList();
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> currentInvestigations() {
        return List.of();
    }

    @Override
    public @NotNull PoliceRecordDto toDto() {
        return new PoliceRecordDtoImp(ownerUniqueIdentifier, createdAtEpochMs);
    }
}

