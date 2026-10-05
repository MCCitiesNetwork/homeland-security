package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.CriminalRecordDto;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.data.record.CriminalRecordDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Implementation of a criminal record.
 * <p>
 * Involved investigations are derived from InvestigationManager at runtime.
 * Wanted level and Jail history are delegated to their respective managers.
 */
public class CriminalRecordImp extends PlayerRecordImp implements CriminalRecord {

    private final WantedLevelManager wantedLevelManager;
    private final JailHistoryManager jailHistoryManager;
    private @Nullable PlayerRecordManager playerRecordManager;

    public CriminalRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            int wantedLevel,
            @NotNull InvestigationManager investigationManager
    ) {
        super(ownerUniqueIdentifier, createdAtEpochMs, investigationManager);
        this.wantedLevelManager = new WantedLevelManager(ownerUniqueIdentifier, wantedLevel);
        this.jailHistoryManager = new JailHistoryManager(ownerUniqueIdentifier);
    }

    public CriminalRecordImp(
            @NotNull UUID ownerUniqueIdentifier,
            long createdAtEpochMs,
            int wantedLevel,
            @NotNull InvestigationManager investigationManager,
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        super(ownerUniqueIdentifier, createdAtEpochMs, investigationManager);
        this.wantedLevelManager = new WantedLevelManager(ownerUniqueIdentifier, wantedLevel, wantedHistory);
        this.jailHistoryManager = new JailHistoryManager(ownerUniqueIdentifier, jailHistory);
    }

    /**
     * Sets the PlayerRecordManager for persisting history entries.
     * This is set after construction to avoid circular dependencies.
     *
     * @param playerRecordManager the manager to use for persistence
     */
    public void setPlayerRecordManager(@Nullable PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;

        // Delegate to managers so they can save history entries
        this.wantedLevelManager.setPlayerRecordManager(playerRecordManager);
        this.jailHistoryManager.setPlayerRecordManager(playerRecordManager);
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> getInvolvedInvestigations() {
        return investigationManager.getInvestigationsByPerpetratorUniqueIdentifier(ownerUniqueIdentifier)
                .stream()
                .filter(inv -> inv.getStatus() == InvestigationStatus.SOLVED)
                .toList();
    }

    @Override
    public int getWantedLevel() {
        return wantedLevelManager.getWantedLevel();
    }

    @Override
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount
    ) {
        wantedLevelManager.recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount);
    }

    @Override
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata
    ) {
        wantedLevelManager.recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata);
    }

    @Override
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes
    ) {
        wantedLevelManager.recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata, sentenceMinutes);
    }

    @Override
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes,
            long fineCents
    ) {
        wantedLevelManager.recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata, sentenceMinutes, fineCents);
    }

    @Override
    public boolean removeCharge(@NotNull String actorIdentifier, @Nullable String reason, @NotNull UUID chargeChangeUuid) {
        // Only a charge still counted against them: one a jailing already answered for is not theirs
        // to be let off, and taking its points would lower a level it no longer makes up.
        return WantedChargeLedger.isOutstanding(this, chargeChangeUuid)
                && wantedLevelManager.removeCharge(actorIdentifier, reason, chargeChangeUuid);
    }

    /**
     * Forgets wanted entries of a deleted case and takes their points off the level, without a
     * ledger row or an event. See {@link WantedLevelManager#erase}.
     */
    public void eraseWantedEntries(@NotNull Set<UUID> changeUuids, int pointsToRemove) {
        wantedLevelManager.erase(changeUuids, pointsToRemove);
    }

    /** Forgets jail events of a deleted case. See {@link JailHistoryManager#erase}. */
    public void eraseJailEntries(@NotNull Set<UUID> changeUuids) {
        jailHistoryManager.erase(changeUuids);
    }

    /** Swaps in an amended copy of a jail event. See {@link JailHistoryManager#replace}. */
    public void replaceJailEntry(@NotNull JailHistoryDto amended) {
        jailHistoryManager.replace(amended);
    }

    @Override
    public void release(@NotNull String actorIdentifier, @Nullable String reason) {
        wantedLevelManager.release(actorIdentifier, reason);
    }

    @Override
    public @NotNull Collection<WantedLevelHistoryEntryDto> getWantedLevelHistory() {
        return wantedLevelManager.getWantedLevelHistory();
    }

    @Override
    public @NotNull JailHistoryDto  recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull Player player,
            @NotNull Region region
    ) {
        return jailHistoryManager.recordJail(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, metadata, player, region);
    }
    @Override
    public @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            @Nullable String metadata
    ) {
        return jailHistoryManager.recordRecapture(actorIdentifier, reason, jailRegionIdentifier, metadata);
    }

    @Override
    public @NotNull JailHistoryDto  recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull OfflinePlayer player
    ) {
        return jailHistoryManager.recordRelease(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, metadata, player);
    }

    public @NotNull Collection<JailHistoryDto> getJailHistory() {
        return jailHistoryManager.getJailHistory();
    }


    @Override
    public @NotNull CriminalRecordDto toDto() {
        return new CriminalRecordDtoImp(ownerUniqueIdentifier, createdAtEpochMs, wantedLevelManager.getWantedLevel());
    }
}