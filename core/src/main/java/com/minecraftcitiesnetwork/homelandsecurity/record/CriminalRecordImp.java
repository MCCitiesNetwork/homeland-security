package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecordDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.VictimNoteConversion;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelManager;

/**
 * Implementation of a criminal record.
 * <p>
 * Involved investigations are derived from InvestigationManager at runtime.
 * Wanted level and Jail history are delegated to their respective managers.
 */
public class CriminalRecordImp extends PlayerRecordImp implements CriminalRecord {

    private final @NotNull WantedLevelManager wantedLevelManager;
    private final @NotNull JailHistoryManager jailHistoryManager;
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
    public void setPlayerRecordManager(@NotNull PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;

        // Delegate to managers so they can save history entries
        this.wantedLevelManager.setPlayerRecordManager(playerRecordManager);
        this.jailHistoryManager.setPlayerRecordManager(playerRecordManager);
    }

    @Override
    public @NotNull Collection<Investigation<?, ?>> involvedInvestigations() {
        return investigationManager.getInvestigationsByPerpetratorUniqueIdentifier(ownerUniqueIdentifier)
                .stream()
                .filter(inv -> inv.status() == InvestigationStatus.SOLVED)
                .toList();
    }

    @Override
    public int wantedLevel() {
        return wantedLevelManager.wantedLevel();
    }

    /** As {@link WantedLevelManager#victimNamed}: the copy in memory catching up with the table. Main thread. */
    public void victimNamed(@NotNull VictimNoteConversion.Converted converted) {
        wantedLevelManager.victimNamed(converted);
    }

    @Override
    public void recordWantedLevelChange(@NotNull WantedLevelChange change) {
        wantedLevelManager.recordWantedLevelChange(change);
    }

    @Override
    public boolean removeCharge(@NotNull String actorIdentifier, @NotNull String reason, @NotNull UUID chargeChangeUuid) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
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
    public void release(@NotNull String actorIdentifier, @NotNull String reason) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        wantedLevelManager.release(actorIdentifier, reason);
    }

    @Override
    public @NotNull Collection<WantedLevelHistoryEntryDto> wantedLevelHistory() {
        return wantedLevelManager.wantedLevelHistory();
    }

    @Override
    public @NotNull JailHistoryDto recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull String metadata,
            @NotNull Player player,
            @NotNull Region region
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(region, "region");
        return jailHistoryManager.recordJail(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, metadata, player, region);
    }

    @Override
    public @NotNull JailHistoryDto recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull Player player,
            @NotNull Region region
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(region, "region");
        return jailHistoryManager.recordJail(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, player, region);
    }

    @Override
    public @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            @NotNull String metadata
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        Objects.requireNonNull(metadata, "metadata");
        return jailHistoryManager.recordRecapture(actorIdentifier, reason, jailRegionIdentifier, metadata);
    }

    @Override
    public @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        return jailHistoryManager.recordRecapture(actorIdentifier, reason, jailRegionIdentifier);
    }

    @Override
    public @NotNull JailHistoryDto recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull String metadata,
            @NotNull OfflinePlayer player
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(player, "player");
        return jailHistoryManager.recordRelease(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, metadata, player);
    }

    @Override
    public @NotNull JailHistoryDto recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @NotNull OfflinePlayer player
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
        Objects.requireNonNull(player, "player");
        return jailHistoryManager.recordRelease(actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, player);
    }

    public @NotNull Collection<JailHistoryDto> jailHistory() {
        return jailHistoryManager.jailHistory();
    }


    @Override
    public @NotNull CriminalRecordDto toDto() {
        return new CriminalRecordDtoImp(ownerUniqueIdentifier, createdAtEpochMs, wantedLevelManager.wantedLevel());
    }
}