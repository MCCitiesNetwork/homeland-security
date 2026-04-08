package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.PoliceRecordDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.data.record.PoliceRecordDtoImp;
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
    public @NotNull Collection<Investigation<?, ?>> getCompletedInvestigations() {
        return investigationManager.getInvestigationsByDetectiveUniqueIdentifier(ownerUniqueIdentifier)
                .stream()
                .filter(inv -> inv.getStatus() == InvestigationStatus.SOLVED)
                .toList();
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getCurrentInvestigations() {
        return List.of();
    }

    @Override
    public @NotNull PoliceRecordDto toDto() {
        return new PoliceRecordDtoImp(ownerUniqueIdentifier, createdAtEpochMs);
    }
}

