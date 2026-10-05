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
import java.util.OptionalLong;
import java.util.Set;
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
        recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata, null);
    }

    /**
     * Applies a signed wanted level change, attaching metadata and the minutes of sentence it adds.
     * <p>
     * The time belongs to the charge, not to the point: a murder and a trespass can both be one point
     * and cost very different sentences. It is kept only when the change raises the level, since a
     * reduction is not something anybody is sentenced for.
     *
     * @param sentenceMinutes the minutes this charge adds to a sentence, or null for a charge priced
     *                        at the jail dialog's minutes per wanted point
     */
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes
    ) {
        recordWantedLevelChange(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata,
                sentenceMinutes, 0L);
    }

    /**
     * Applies a signed wanted level change, attaching metadata, the minutes of sentence it adds and
     * the fine it costs.
     * <p>
     * The fine belongs to the charge the way the time does, and like the time it is kept only when
     * the change raises the level. It is levied when the player is jailed for the charge, not here.
     *
     * @param fineCents the fine this charge costs in cents; zero files a charge that costs nothing
     */
    public void recordWantedLevelChange(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes,
            long fineCents
    ) {
        apply(actorIdentifier, reason, investigationUniqueIdentifier, amount, metadata,
                amount > 0 ? sentenceMinutes : null,
                amount > 0 && fineCents > 0L ? OptionalLong.of(fineCents) : OptionalLong.empty(), null);
    }

    /**
     * Takes one charge back: its points leave the level, and the removal names the charge so its
     * time leaves every sentence worked out from here on.
     * <p>
     * Refused, recording nothing, when the identifier names no charge in this history, when the
     * charge has already been removed, or when the level is already 0 and there is nothing to take.
     * Whether the charge is still outstanding - filed since the last jailing - is the caller's
     * question, because it needs the jail history this class does not hold.
     *
     * @param actorIdentifier who removed it
     * @param reason          why, or null
     * @param chargeChangeUuid the {@code changeUuid} of the charge to remove
     * @return true when the charge was removed
     */
    public boolean removeCharge(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @NotNull UUID chargeChangeUuid
    ) {
        WantedLevelHistoryEntryDto charge = null;
        for (WantedLevelHistoryEntryDto entry : wantedLevelHistory) {
            if (chargeChangeUuid.equals(entry.removesChangeUuid())) {
                return false; // already removed
            }
            if (chargeChangeUuid.equals(entry.changeUuid())) {
                charge = entry;
            }
        }
        if (charge == null || !charge.isCharge()) {
            return false;
        }

        int points = charge.newWantedLevel() - charge.previousWantedLevel();
        return apply(actorIdentifier, reason, charge.investigationUniqueIdentifier(), -points, null,
                null, OptionalLong.empty(), chargeChangeUuid);
    }

    /**
     * The single mutation path every change above goes through.
     *
     * @return true when the level changed and the entry was recorded
     */
    private boolean apply(
            @NotNull String actorIdentifier,
            @Nullable String reason,
            @Nullable UUID investigationUniqueIdentifier,
            int amount,
            @Nullable String metadata,
            @Nullable Integer sentenceMinutes,
            @NotNull OptionalLong fineCents,
            @Nullable UUID removesChangeUuid
    ) {
        int oldWanted = wantedLevel;
        int newWanted = Math.max(0, oldWanted + amount);
        if (newWanted == oldWanted) {
            return false;
        }
        wantedLevel = newWanted;

        WantedLevelHistoryEntryDto entry = WantedLevelHistoryEntryDtoImp.create(
                ownerUniqueIdentifier,
                oldWanted,
                newWanted,
                actorIdentifier,
                reason,
                investigationUniqueIdentifier,
                metadata,
                sentenceMinutes,
                removesChangeUuid,
                fineCents
        );

        wantedLevelHistory.add(entry);

        eventPublisher.publish(new WantedLevelChangedEvent(entry, ownerUniqueIdentifier));

        // Persist to database if manager is available
        if (playerRecordManager != null) {
            playerRecordManager.saveWantedLevelHistoryEntry(entry);
        }
        return true;
    }

    /**
     * Forgets entries as if they had never been filed, and takes points off the level.
     * <p>
     * Deliberately not a change: nothing is ledgered, announced or saved. This is how a deleted case
     * leaves the record, and a ledger row or a {@link WantedLevelChangedEvent} would be the crime
     * announcing itself on the way out. The caller deletes the stored rows and saves the level.
     *
     * @param changeUuids    the entries to forget
     * @param pointsToRemove points to take off the level, floored at zero
     */
    public void erase(@NotNull Set<UUID> changeUuids, int pointsToRemove) {
        wantedLevelHistory.removeIf(entry -> changeUuids.contains(entry.changeUuid()));
        wantedLevel = Math.max(0, wantedLevel - Math.max(0, pointsToRemove));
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