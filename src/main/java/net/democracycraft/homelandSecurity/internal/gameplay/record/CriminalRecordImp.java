package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.CriminalRecordDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.data.record.CriminalRecordDtoImp;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of a criminal record.
 * <p>
 * Involved investigations are derived from InvestigationManager at runtime.
 * Wanted level is stored and can be modified.
 */
public class CriminalRecordImp extends PlayerRecordImp implements CriminalRecord {

    private int wantedLevel;
    private final List<WantedLevelHistoryEntryDto> wantedLevelHistory;
    private @Nullable PlayerRecordManager playerRecordManager;

    public CriminalRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            int wantedLevel,
            @NotNull InvestigationManager investigationManager
    ) {
        super(ownerUniqueIdentifier, createdAtEpochMs, investigationManager);
        this.wantedLevel = Math.max(0, wantedLevel);
        this.wantedLevelHistory = new ArrayList<>();
    }

    public CriminalRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            int wantedLevel,
            @NotNull InvestigationManager investigationManager,
            @NotNull Collection<WantedLevelHistoryEntryDto> history
    ) {
        super(ownerUniqueIdentifier, createdAtEpochMs, investigationManager);
        this.wantedLevel = Math.max(0, wantedLevel);
        this.wantedLevelHistory = new ArrayList<>(history);
    }

    /**
     * Sets the PlayerRecordManager for persisting history entries.
     * This is set after construction to avoid circular dependencies.
     *
     * @param playerRecordManager the manager to use for persistence
     */
    public void setPlayerRecordManager(@Nullable PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvolvedInvestigations() {
        return investigationManager.getInvestigationsByPerpetratorUniqueIdentifier(ownerUniqueIdentifier)
                .stream()
                .filter(inv -> inv.getStatus() == InvestigationStatus.CLOSED)
                .toList();
    }

    @Override
    public int getWantedLevel() {
        return wantedLevel;
    }

    @Override
    public void addWantedLevel(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        this.wantedLevel += amount;
    }

    @Override
    public void removeWantedLevel(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        this.wantedLevel = Math.max(0, this.wantedLevel - amount);
    }

    @Override
    public void recordCapture(@NotNull UUID capturedByUniqueIdentifier) {
        if (this.wantedLevel <= 0) {
            return; // Nothing to record if not wanted
        }

        WantedLevelHistoryEntryDto entry = new WantedLevelHistoryEntryDtoImp(
                ownerUniqueIdentifier,
                System.currentTimeMillis(),
                this.wantedLevel,
                capturedByUniqueIdentifier
        );

        wantedLevelHistory.add(entry);

        // Persist to database if manager is available
        if (playerRecordManager != null) {
            playerRecordManager.saveWantedLevelHistoryEntry(entry);
        }
    }

    @Override
    public void release() {
        this.wantedLevel = 0;
    }

    @Override
    public @NotNull Collection<WantedLevelHistoryEntryDto> getWantedLevelHistory() {
        return Collections.unmodifiableList(wantedLevelHistory);
    }

    @Override
    public @NotNull CriminalRecordDto toDto() {
        return new CriminalRecordDtoImp(ownerUniqueIdentifier, createdAtEpochMs, wantedLevel);
    }
}

