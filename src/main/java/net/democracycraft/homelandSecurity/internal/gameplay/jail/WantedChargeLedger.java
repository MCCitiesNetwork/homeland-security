package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuSettings;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Works out which of a criminal's wanted charges have not been answered for yet, and what they cost.
 * <p>
 * A jailing settles everything on the record up to the moment it happened: whatever the player was
 * wanted for before being locked up, they served for. So does anything else that takes the level to
 * zero - an admin clearing it, or the last charge being removed - because a level of zero says
 * nothing is left. The charges that still count against them are the ones filed <em>since the later
 * of those two moments</em>, less any that were removed by name. That is exactly the list an officer
 * wants in front of them when writing the reason for the next arrest, and the list the sentence is
 * added up from.
 * <p>
 * Reached through {@link net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager}: the
 * rule is about jailing, so the jailing manager owns it, and this class only holds the arithmetic.
 */
public final class WantedChargeLedger {

    private WantedChargeLedger() {
    }

    /**
     * The wanted charges still counted against the criminal.
     *
     * @param record the criminal's record
     * @return the outstanding charges, oldest first; empty when nothing is outstanding
     */
    public static @NotNull List<WantedLevelHistoryEntryDto> outstandingEntries(@NotNull CriminalRecord record) {
        return outstandingEntries(record.getWantedLevelHistory(), record.getJailHistory());
    }

    /**
     * The wanted charges still counted against a criminal with this history.
     * <p>
     * Only increases count. A pardon or a released sentence lowers the level without being something
     * the player is wanted <em>for</em>, and listing it as a charge would read as an accusation.
     *
     * @param wantedHistory every wanted change on the record, in any order
     * @param jailHistory   every jail event on the record, in any order
     * @return the outstanding charges, oldest first
     */
    public static @NotNull List<WantedLevelHistoryEntryDto> outstandingEntries(
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        long settledAt = Math.max(lastJailedAtEpochMs(jailHistory), lastClearedAtEpochMs(wantedHistory));

        Set<UUID> removed = new HashSet<>();
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (entry.removesChangeUuid() != null) {
                removed.add(entry.removesChangeUuid());
            }
        }

        List<WantedLevelHistoryEntryDto> outstanding = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (entry.changedAtEpochMs() <= settledAt) {
                continue; // already answered for
            }
            if (!entry.isCharge()) {
                continue; // a reduction is not a charge
            }
            if (removed.contains(entry.changeUuid())) {
                continue; // taken back by name
            }
            outstanding.add(entry);
        }

        outstanding.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs));
        return outstanding;
    }

    /**
     * Whether this charge is still counted against the criminal.
     *
     * @param record           the criminal's record
     * @param chargeChangeUuid the {@code changeUuid} of the charge
     * @return true when it is one of {@link #outstandingEntries}
     */
    public static boolean isOutstanding(@NotNull CriminalRecord record, @NotNull UUID chargeChangeUuid) {
        return outstandingEntries(record).stream()
                .anyMatch(charge -> charge.changeUuid().equals(chargeChangeUuid));
    }

    /**
     * What one point of a charge with no time of its own is worth: {@code minutes-per-wanted-point}
     * of the jail dialog, read per call so a reload moves it.
     *
     * @param jailConfirmMenu the jail dialog's settings
     * @return the minutes, or 0 while that file has not loaded yet
     */
    public static int minutesPerUntimedPoint(@NotNull Supplier<JailConfirmMenuSettings> jailConfirmMenu) {
        try {
            return Math.max(0, jailConfirmMenu.get().minutesPerWantedPoint());
        } catch (IllegalStateException notLoadedYet) {
            return 0;
        }
    }

    /**
     * The reasons of {@link #outstandingEntries}, in the order they were filed.
     * <p>
     * Duplicates are kept: two entries reading the same thing are two separate offences, and folding
     * them into one would quietly halve what the player is answering for.
     *
     * @param record the criminal's record
     * @return the outstanding reasons, oldest first; entries filed without a reason are skipped
     */
    public static @NotNull List<String> outstandingReasons(@NotNull CriminalRecord record) {
        List<String> reasons = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : outstandingEntries(record)) {
            String reason = entry.reason();
            if (reason != null && !reason.isBlank()) {
                reasons.add(reason.trim());
            }
        }
        return reasons;
    }

    /**
     * The sentence the outstanding charges add up to, in minutes.
     *
     * @param record                 the criminal's record
     * @param minutesPerUntimedPoint what one point of a charge with no time of its own is worth
     * @return the total minutes, never negative
     */
    public static long outstandingSentenceMinutes(@NotNull CriminalRecord record, int minutesPerUntimedPoint) {
        return sentenceMinutes(outstandingEntries(record), minutesPerUntimedPoint);
    }

    /**
     * The sentence these charges add up to, in minutes.
     *
     * @param charges                the charges to add up
     * @param minutesPerUntimedPoint what one point of a charge with no time of its own is worth
     * @return the total minutes, never negative
     */
    public static long sentenceMinutes(
            @NotNull Collection<WantedLevelHistoryEntryDto> charges,
            int minutesPerUntimedPoint
    ) {
        long total = 0L;
        for (WantedLevelHistoryEntryDto charge : charges) {
            total += sentenceMinutesOf(charge, minutesPerUntimedPoint);
        }
        return total;
    }

    /**
     * What one charge adds to a sentence, in minutes.
     * <p>
     * Its own time when it has some. A charge filed before charges carried time has none, and is
     * priced the way every charge used to be: its points times the jail dialog's rate.
     *
     * @param charge                 the charge
     * @param minutesPerUntimedPoint what one point of a charge with no time of its own is worth
     * @return the minutes, never negative; zero for an entry that is not a charge
     */
    public static long sentenceMinutesOf(@NotNull WantedLevelHistoryEntryDto charge, int minutesPerUntimedPoint) {
        if (!charge.isCharge()) {
            return 0L;
        }
        Integer own = charge.sentenceMinutes();
        if (own != null) {
            return Math.max(0, own);
        }
        int points = charge.newWantedLevel() - charge.previousWantedLevel();
        return (long) points * Math.max(0, minutesPerUntimedPoint);
    }

    /**
     * When the criminal was last jailed, or 0 when they never were.
     */
    private static long lastJailedAtEpochMs(@NotNull Collection<JailHistoryDto> jailHistory) {
        // A recapture counts as much as a jailing here: it is the moment a fugitive answered for
        // the escape, and without it the escape charge would stay outstanding for good - they
        // would finish the sentence and be arrested for it again at the gate.
        long lastJailedAt = 0L;
        for (JailHistoryDto entry : jailHistory) {
            boolean answersForWhatCameBefore = entry.eventType() == JailHistoryDto.JailHistoryType.JAIL
                    || entry.eventType() == JailHistoryDto.JailHistoryType.RECAPTURE;
            if (answersForWhatCameBefore && entry.eventAtEpochMs() > lastJailedAt) {
                lastJailedAt = entry.eventAtEpochMs();
            }
        }
        return lastJailedAt;
    }

    /**
     * When the wanted level last reached zero, or 0 when it never did.
     * <p>
     * Without this cut a charge an admin cleared would come back. The level would say the player
     * owes nothing, and the next charge filed would bring the cleared one's time along with it.
     */
    private static long lastClearedAtEpochMs(@NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory) {
        long lastClearedAt = 0L;
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (entry.newWantedLevel() == 0 && entry.changedAtEpochMs() > lastClearedAt) {
                lastClearedAt = entry.changedAtEpochMs();
            }
        }
        return lastClearedAt;
    }
}
