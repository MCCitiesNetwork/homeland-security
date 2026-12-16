package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Manages the wanted level and its history for a specific criminal record.
 */
public class WantedLevelManager {

    private final @NotNull UUID ownerUniqueIdentifier;
    private int wantedLevel;
    private final @NotNull List<WantedLevelHistoryEntryDto> wantedLevelHistory;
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
    public void setPlayerRecordManager(@NotNull PlayerRecordManager playerRecordManager) {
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

    public int wantedLevel() {
        return wantedLevel;
    }

    /**
     * Applies a signed wanted level change. Single mutation path: clamps at 0, appends the
     * history entry, fires {@link WantedLevelChangedEvent} (its only firing point) and persists
     * the entry. No-op changes (for example removing from 0) record nothing.
     * <p>
     * The time belongs to the charge, not to the point: a murder and a trespass can both be one point
     * and cost very different sentences. The minutes, the fine, the victim and the judgement are kept
     * only when the change raises the level, since a reduction is not something anybody is sentenced
     * for. The fine is levied when the player is jailed for the charge, not here.
     * <p>
     * Must be called on the main thread — the event is a synchronous Bukkit event.
     *
     * @param change what is being changed, and by whom
     */
    public void recordWantedLevelChange(@NotNull WantedLevelChange change) {
        boolean raises = change.amount() > 0;
        apply(change.amount(), entry -> {
            entry.actor(change.actorIdentifier());
            change.reason().ifPresent(entry::reason);
            change.investigation().ifPresent(entry::investigation);
            change.metadata().ifPresent(entry::metadata);
            if (raises) {
                change.sentenceMinutes().ifPresent(entry::sentenceMinutes);
                if (change.fineCents() > 0L) {
                    entry.fineCents(change.fineCents());
                }
                change.victim().ifPresent(entry::victim);
                change.judgedBy().ifPresent(entry::judgedBy);
            }
        });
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
     * @param reason          why
     * @param chargeChangeUuid the {@code changeUuid} of the charge to remove
     * @return true when the charge was removed
     */
    public boolean removeCharge(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull UUID chargeChangeUuid
    ) {
        WantedLevelHistoryEntryDto charge = null;
        for (WantedLevelHistoryEntryDto entry : wantedLevelHistory) {
            if (entry.removesChangeUuid().filter(chargeChangeUuid::equals).isPresent()) {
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
        WantedLevelHistoryEntryDto removed = charge;
        return apply(-points, entry -> {
            entry.actor(actorIdentifier);
            entry.reason(reason);
            removed.investigationUniqueIdentifier().ifPresent(entry::investigation);
            entry.removes(chargeChangeUuid);
        });
    }

    /**
     * The single mutation path every change above goes through.
     *
     * @param describe fills in what the entry says, once the levels it moves between are known
     * @return true when the level changed and the entry was recorded
     */
    private boolean apply(int amount, @NotNull Consumer<WantedLevelHistoryEntryDto.Builder> describe) {
        int oldWanted = wantedLevel;
        int newWanted = Math.max(0, oldWanted + amount);
        if (newWanted == oldWanted) {
            return false;
        }
        wantedLevel = newWanted;

        WantedLevelHistoryEntryDto.Builder builder = WantedLevelHistoryEntryDto.builder(ownerUniqueIdentifier, oldWanted, newWanted);
        describe.accept(builder);
        WantedLevelHistoryEntryDto entry = builder.build();

        wantedLevelHistory.add(entry);

        eventPublisher.publish(new WantedLevelChangedEvent(entry, ownerUniqueIdentifier));

        // Persist to database if manager is available
        if (playerRecordManager != null) {
            playerRecordManager.saveWantedLevelHistoryEntry(entry);
        }
        return true;
    }

    /**
     * Gives every entry here that still carries this note the account it named, the way the stored
     * rows were just given it. Nothing is ledgered or saved: the table already holds it, and this is
     * the copy in memory catching up, so a record read before the conversion does not hand a void a
     * point with no victim.
     */
    public void victimNamed(@NotNull VictimNoteConversion.Converted converted) {
        wantedLevelHistory.replaceAll(entry -> withVictim(entry, converted));
    }

    /**
     * The entry with the account its note names and the bare name in the note's place, as the table
     * now holds it, or the entry as it is when the note is another's. Matched without regard to case,
     * as the table's collation matches it.
     */
    public static @NotNull WantedLevelHistoryEntryDto withVictim(@NotNull WantedLevelHistoryEntryDto entry,
            @NotNull VictimNoteConversion.Converted converted) {
        if (entry.victimUniqueIdentifier().isPresent() || !entry.metadata().filter(converted.note()::equalsIgnoreCase).isPresent()) {
            return entry;
        }
        return entry.withVictim(converted.victim(), converted.name());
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
    public void release(@NotNull String actorIdentifier, @NotNull String reason) {
        recordWantedLevelChange(WantedLevelChange.of(actorIdentifier, -wantedLevel).reason(reason).build());
    }

    public @NotNull Collection<WantedLevelHistoryEntryDto> wantedLevelHistory() {
        return Collections.unmodifiableList(wantedLevelHistory);
    }
}