package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedLevelChangedEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Manages the wanted level and its history for a specific criminal record.
 */
public class WantedLevelManager {

    private final UUID ownerUniqueIdentifier;
    private int wantedLevel;
    private final List<WantedLevelHistoryEntryDto> wantedLevelHistory;
    private @Nullable PlayerRecordManager playerRecordManager;
    private @NotNull EventPublisher eventPublisher = EventPublisher.bukkit();

    public WantedLevelManager(@NotNull UUID ownerUniqueIdentifier, int initialWantedLevel) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.wantedLevel = Math.max(0, initialWantedLevel);
        this.wantedLevelHistory = new ArrayList<>();
    }

    public WantedLevelManager(
            @NotNull UUID ownerUniqueIdentifier,
            int initialWantedLevel,
            @NotNull Collection<WantedLevelHistoryEntryDto> history
    ) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.wantedLevel = Math.max(0, initialWantedLevel);
        this.wantedLevelHistory = new ArrayList<>(history);
    }

    /**
     * Sets the PlayerRecordManager for persisting history entries.
     *
     * @param playerRecordManager the manager to use for persistence
     */
    public void setPlayerRecordManager(@Nullable PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;
    }

    /**
     * Redirects the announcement. Defaults to Bukkit's own dispatch; a test collects instead.
     *
     * @param eventPublisher where a wanted level change is announced
     */
    public void setEventPublisher(@NotNull EventPublisher eventPublisher) {
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
    }

    public int getWantedLevel() {
        return wantedLevel;
    }

    /**
     * Applies a signed wanted level change. Single mutation path: clamps at 0, appends the
     * history entry, fires {@link WantedLevelChangedEvent} (its only firing point) and persists
     * the entry. No-op changes (for example removing from 0) record nothing.
     * <p>
     * Must be called on the main thread — the event is a synchronous Bukkit event.
     *
     * @param actorIdentifier text identifier of who caused the change ({@code player:Steve},
     *                        {@code admin:console}, {@code system:case-solved}, ...)
     * @param reason the reason for the change, or null
     * @param investigationUniqueIdentifier the related investigation, or null when none
     * @param amount the signed amount to apply
     */
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount
    ) {
        recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, null);
    }

    /**
     * Applies a signed wanted level change, attaching metadata to the history entry.
     * <p>
     * Same single mutation path as the four-argument form, which delegates here: the metadata rides
     * along on the ledger entry rather than being written anywhere else, so a change and the context
     * it was made in cannot come apart.
     *
     * @param metadata a readable, labelled note about this change ({@code Victim: Steve}). The
     *                 history screens print it through {@code %metadata%} exactly as it is stored,
     *                 so this is text somebody reads, not structured data. Null when there is none
     */
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata
    ) {
        int oldWanted = wantedLevel;
        int newWanted = Math.max(0, oldWanted + amount);
        if (newWanted == oldWanted) {
            return;
        }
        wantedLevel = newWanted;

        WantedLevelHistoryEntryDto entry = WantedLevelHistoryEntryDtoImp.create(
                ownerUniqueIdentifier,
                oldWanted,
                newWanted,
                actorIdentifier,
                reason,
                investigationUniqueIdentifier,
                metadata
        );

        wantedLevelHistory.add(entry);

        eventPublisher.publish(new WantedLevelChangedEvent(entry, ownerUniqueIdentifier));

        // Persist to database if manager is available
        if (playerRecordManager != null) {
            playerRecordManager.saveWantedLevelHistoryEntry(entry);
        }
    }

    /**
     * Zeroes the wanted level through {@link #recordWantedLevelChange}, so the release is
     * ledgered like every other change. Does nothing when the level is already 0.
     */
    public void release(@NotNull String actorIdentifier, @Nullable String reason) {
        recordWantedLevelChange(actorIdentifier, reason, null, -wantedLevel);
    }

    public @NotNull Collection<WantedLevelHistoryEntryDto> getWantedLevelHistory() {
        return Collections.unmodifiableList(wantedLevelHistory);
    }
}