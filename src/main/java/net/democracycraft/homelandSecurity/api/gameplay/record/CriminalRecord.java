package net.democracycraft.homelandSecurity.api.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.CriminalRecordDto;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

/**
 * Represents a criminal record for a player.
 * <p>
 * Tracks the player's involvement as a perpetrator in investigations,
 * their current wanted level, and their jail history.
 */
public interface CriminalRecord extends PlayerRecord {

    /**
     * Gets completed investigations where this player was a perpetrator.
     * <p>
     * Only returns investigations with COMPLETED status.
     * Incomplete investigations don't count against a player's record.
     * This is derived from InvestigationManager at runtime.
     *
     * @return collection of completed investigations
     */
    @NotNull Collection<Investigation<?, ?>> getInvolvedInvestigations();

    /**
     * Gets the current wanted level.
     *
     * @return the wanted level (0 or higher)
     */
    int getWantedLevel();

    /**
     * Applies a wanted level change. This is the only way the wanted level mutates:
     * it clamps the result at 0, appends a history entry, fires the
     * {@code WantedLevelChangedEvent} (single firing point) and persists the entry.
     * A change that leaves the level untouched (for example removing from 0) is a no-op.
     * <p>
     * Must be called on the main thread — the event is a synchronous Bukkit event.
     * The actor follows the audit identity convention: {@code player:Steve},
     * {@code admin:console}, {@code system:case-solved}, ...
     *
     * @param actorIdentifier text identifier of who caused the change
     * @param reason the reason for the wanted level change, or null
     * @param investigationUniqueIdentifier the related investigation, or null when none
     * @param amount the signed amount to apply
     */
    void recordWantedLevelChange(@NotNull String actorIdentifier, @Nullable String reason, @Nullable UUID investigationUniqueIdentifier, int amount);

    /**
     * Applies a signed wanted level change with extra context attached to the ledger entry.
     * <p>
     * The same single mutation path; the metadata rides on the entry rather than being stored
     * separately, so a change and the context it was made in cannot come apart. Used by manually
     * filed entries to record who the victim was.
     *
     * @param actorIdentifier               text identifier of who caused the change
     * @param reason                        the reason for the change, or null
     * @param investigationUniqueIdentifier the related investigation, or null when none
     * @param amount                        the signed amount to apply
     * @param metadata                      a readable, labelled note about this change - the history
     *                                      screens print it as it is, so it is text somebody reads
     *                                      ({@code Victim: Steve}), not structured data; null when
     *                                      there is none
     */
    void recordWantedLevelChange(@NotNull String actorIdentifier, @Nullable String reason, @Nullable UUID investigationUniqueIdentifier, int amount, @Nullable String metadata);

    /**
     * Files a wanted level change carrying the minutes of sentence it adds.
     * <p>
     * The same single mutation path. The minutes are kept only when the change raises the level:
     * they belong to the charge, and a reduction is not a charge.
     *
     * @param actorIdentifier               text identifier of who caused the change
     * @param reason                        the reason for the change, or null
     * @param investigationUniqueIdentifier the related investigation, or null when none
     * @param amount                        the signed amount to apply
     * @param metadata                      a readable, labelled note about this change, or null
     * @param sentenceMinutes               the minutes this charge adds to a sentence, or null for
     *                                      one priced at the jail dialog's minutes per wanted point
     */
    void recordWantedLevelChange(@NotNull String actorIdentifier, @Nullable String reason, @Nullable UUID investigationUniqueIdentifier, int amount, @Nullable String metadata, @Nullable Integer sentenceMinutes);

    /**
     * Files a wanted level change carrying the minutes of sentence it adds and the fine it costs.
     * <p>
     * The same single mutation path. Like the minutes, the fine is kept only when the change raises
     * the level. It is levied when the player is jailed for the charge, not when it is filed.
     *
     * @param actorIdentifier               text identifier of who caused the change
     * @param reason                        the reason for the change, or null
     * @param investigationUniqueIdentifier the related investigation, or null when none
     * @param amount                        the signed amount to apply
     * @param metadata                      a readable, labelled note about this change, or null
     * @param sentenceMinutes               the minutes this charge adds to a sentence, or null for
     *                                      one priced at the jail dialog's minutes per wanted point
     * @param fineCents                     the fine this charge costs in cents; zero for none
     */
    void recordWantedLevelChange(@NotNull String actorIdentifier, @Nullable String reason, @Nullable UUID investigationUniqueIdentifier, int amount, @Nullable String metadata, @Nullable Integer sentenceMinutes, long fineCents);

    /**
     * Removes one outstanding charge: its points leave the wanted level and its time leaves the
     * sentence. Recorded through the same mutation path, as an entry naming the charge it removes.
     * <p>
     * Refused, recording nothing, when the identifier names no charge that is still outstanding -
     * one filed since the last jailing and not already removed.
     * <p>
     * Must be called on the main thread — the event is a synchronous Bukkit event.
     *
     * @param actorIdentifier  text identifier of who removed it
     * @param reason           why it was removed, or null
     * @param chargeChangeUuid the {@code changeUuid} of the charge to remove
     * @return true when the charge was removed
     */
    boolean removeCharge(@NotNull String actorIdentifier, @Nullable String reason, @NotNull UUID chargeChangeUuid);

    /**
     * Releases the criminal, resetting their wanted level to 0 through
     * {@link #recordWantedLevelChange}, so the zeroing is ledgered and fires the event.
     * Should be called after the criminal has served their time or been processed.
     *
     * @param actorIdentifier text identifier of who caused the release
     * @param reason the reason for the release, or null
     */
    void release(@NotNull String actorIdentifier, @Nullable String reason);

    /**
     * Gets the history of all capture events for this criminal.
     *
     * @return collection of wanted level history entries, ordered by capture time
     */
    @NotNull Collection<WantedLevelHistoryEntryDto> getWantedLevelHistory();

    /**
     * Records a jailing event, adding it to the history and firing the respective event.
     *
     * @param actorIdentifier the identifier of the actor who jailed the player
     * @param reason the reason for jailing
     * @param jailRegionIdentifier the identifier of the jail region
     * @param sentenceLengthMs the length of the sentence in milliseconds
     * @param metadata a readable, labelled note about this jailing, shown as it is by the history
     *                 screens - not structured data; null when there is none
     * @param player the player being jailed
     * @param region the jail region
     */
     @NotNull JailHistoryDto recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull Player player,
            @NotNull Region region
    );

    /**
     * Records a fugitive being brought back into custody.
     * <p>
     * Not a jailing: the sentence they escaped from is resumed rather than replaced, so this event
     * carries no clock of its own. It does mark the moment their escape was answered for, which is
     * what stops the escape charge outstanding against them for good.
     *
     * @param actorIdentifier the identifier of the actor who recaptured them, or their own when
     *                        they surrendered
     * @param reason the reason recorded for the recapture
     * @param jailRegionIdentifier the identifier of the jail region they are held in
     * @param metadata a readable, labelled note about this recapture, shown as it is by the history
     *                 screens - not structured data; null when there is none
     */
    @NotNull JailHistoryDto recordRecapture(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            @Nullable String metadata
    );

    /**
     * Records a release event from jail, adding it to the history and firing the respective event.
     *
     * @param actorIdentifier the identifier of the actor who released the player
     * @param reason the reason for release
     * @param jailRegionIdentifier the identifier of the jail region
     * @param sentenceLengthMs the length of the served sentence in milliseconds
     * @param metadata a readable, labelled note about this release, shown as it is by the history
     *                 screens - not structured data; null when there is none
     * @param player the offline player being released
     */
    @NotNull JailHistoryDto  recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull OfflinePlayer player
    );

    /**
     * Gets the history of all jail events for this criminal.
     *
     * @return collection of jail history entries
     */
    @NotNull Collection<JailHistoryDto> getJailHistory();

    @Override
    @NotNull CriminalRecordDto toDto();
}