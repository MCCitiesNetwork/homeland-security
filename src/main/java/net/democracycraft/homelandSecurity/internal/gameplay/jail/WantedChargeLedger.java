package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Works out which of a criminal's wanted entries have not been answered for yet.
 * <p>
 * A jailing settles everything on the record up to the moment it happened: whatever the player was
 * wanted for before being locked up, they served for. So the entries that still count against them
 * are the ones filed <em>since their last jailing</em> — which is exactly the list an officer wants
 * in front of them when writing the reason for the next arrest.
 * <p>
 * Reached through {@link net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager}: the
 * rule is about jailing, so the jailing manager owns it, and this class only holds the arithmetic.
 */
public final class WantedChargeLedger {

    private WantedChargeLedger() {
    }

    /**
     * The wanted entries filed since the criminal's last jailing.
     * <p>
     * Only increases count. A pardon or a released sentence lowers the level without being something
     * the player is wanted <em>for</em>, and listing it as a charge would read as an accusation.
     *
     * @param record the criminal's record
     * @return the outstanding entries, oldest first; empty when the record is clean since the last
     *         jailing, or when the player has never been wanted
     */
    public static @NotNull List<WantedLevelHistoryEntryDto> outstandingEntries(@NotNull CriminalRecord record) {
        long lastJailedAt = lastJailedAtEpochMs(record);

        List<WantedLevelHistoryEntryDto> outstanding = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : record.getWantedLevelHistory()) {
            if (entry.changedAtEpochMs() <= lastJailedAt) {
                continue; // already answered for by that jailing
            }
            if (entry.newWantedLevel() <= entry.previousWantedLevel()) {
                continue; // a reduction is not a charge
            }
            outstanding.add(entry);
        }

        outstanding.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs));
        return outstanding;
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
     * When the criminal was last jailed, or 0 when they never were - in which case their whole
     * wanted history is still outstanding.
     */
    private static long lastJailedAtEpochMs(@NotNull CriminalRecord record) {
        // A recapture counts as much as a jailing here: it is the moment a fugitive answered for
        // the escape, and without it the escape charge would stay outstanding for good - they
        // would finish the sentence and be arrested for it again at the gate.
        long lastJailedAt = 0L;
        for (JailHistoryDto entry : record.getJailHistory()) {
            boolean answersForWhatCameBefore = entry.eventType() == JailHistoryDto.JailHistoryType.JAIL
                    || entry.eventType() == JailHistoryDto.JailHistoryType.RECAPTURE;
            if (answersForWhatCameBefore && entry.eventAtEpochMs() > lastJailedAt) {
                lastJailedAt = entry.eventAtEpochMs();
            }
        }
        return lastJailedAt;
    }
}
