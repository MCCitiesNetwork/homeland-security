package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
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
        return charges(wantedHistory, jailHistory, true);
    }

    /**
     * The charges the criminal no longer answers for - served, removed or cleared - oldest first.
     *
     * @param record the criminal's record
     * @return the past charges, oldest first
     */
    public static @NotNull List<WantedLevelHistoryEntryDto> pastEntries(@NotNull CriminalRecord record) {
        return pastEntries(record.getWantedLevelHistory(), record.getJailHistory());
    }

    /**
     * The charges a criminal with this history no longer answers for, oldest first: exactly the ones
     * {@link #outstandingEntries} leaves out.
     *
     * @param wantedHistory every wanted change on the record, in any order
     * @param jailHistory   every jail event on the record, in any order
     * @return the past charges, oldest first
     */
    public static @NotNull List<WantedLevelHistoryEntryDto> pastEntries(
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        return charges(wantedHistory, jailHistory, false);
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
     * How a charge stands: still owed, or how it stopped being owed.
     */
    public enum Outcome {
        /** Filed since the last jailing and the last clear, and not removed. */
        OUTSTANDING,
        /** A jailing or a recapture answered for it. */
        SERVED,
        /** Taken back by name. */
        REMOVED,
        /** The level went to zero some other way - an admin clear, say - before anyone was jailed for it. */
        CLEARED
    }

    /**
     * How one charge stands, and when it got there.
     *
     * @param outcome   how it stands
     * @param atEpochMs when it was served, removed or cleared; 0 while it is outstanding
     * @param by        the removal or clear entry that ended it, or null when a jailing did or nothing has
     */
    public record ChargeOutcome(
            @NotNull Outcome outcome,
            long atEpochMs,
            @Nullable WantedLevelHistoryEntryDto by
    ) {
    }

    /**
     * How one charge stands. This is the whole rule: the outstanding and past lists are both read
     * off it, so they cannot disagree about a charge.
     * <p>
     * A charge is taken back by a removal naming it, and otherwise settled by the first jailing,
     * recapture or drop to zero at or after the moment it was filed. A jailing wins a tie with a zero
     * entry, because a jailing writes its own clear at custody and that clear is the jailing, not a
     * pardon.
     *
     * @param charge        the charge; anything that is not a charge reads as outstanding
     * @param wantedHistory every wanted change on the record, in any order
     * @param jailHistory   every jail event on the record, in any order
     * @return how it stands
     */
    public static @NotNull ChargeOutcome outcomeOf(
            @NotNull WantedLevelHistoryEntryDto charge,
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        long filedAt = charge.changedAtEpochMs();

        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (charge.changeUuid().equals(entry.removesChangeUuid())) {
                return new ChargeOutcome(Outcome.REMOVED, entry.changedAtEpochMs(), entry);
            }
        }

        JailHistoryDto jailing = jailHistory.stream()
                .filter(event -> settlesEarlierCharges(event) && event.eventAtEpochMs() >= filedAt)
                .min(Comparator.comparingLong(JailHistoryDto::eventAtEpochMs))
                .orElse(null);
        WantedLevelHistoryEntryDto clear = wantedHistory.stream()
                .filter(entry -> entry.newWantedLevel() == 0 && entry.changedAtEpochMs() >= filedAt)
                .min(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs))
                .orElse(null);

        if (jailing != null && (clear == null || jailing.eventAtEpochMs() <= clear.changedAtEpochMs())) {
            return new ChargeOutcome(Outcome.SERVED, jailing.eventAtEpochMs(), null);
        }
        if (clear != null) {
            // Without this a charge an admin cleared would come back: the level would say the player
            // owes nothing, and the next charge filed would bring the cleared one's time with it.
            return new ChargeOutcome(Outcome.CLEARED, clear.changedAtEpochMs(), clear);
        }
        return new ChargeOutcome(Outcome.OUTSTANDING, 0L, null);
    }

    /**
     * The charges on the record that are, or are not, outstanding, oldest first.
     */
    private static @NotNull List<WantedLevelHistoryEntryDto> charges(
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory,
            boolean outstanding
    ) {
        List<WantedLevelHistoryEntryDto> charges = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (!entry.isCharge()) {
                continue; // a reduction is not a charge
            }
            boolean owed = outcomeOf(entry, wantedHistory, jailHistory).outcome() == Outcome.OUTSTANDING;
            if (owed == outstanding) {
                charges.add(entry);
            }
        }

        charges.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs));
        return charges;
    }

    /**
     * Whether a jail event answers for the charges filed before it.
     * <p>
     * A recapture counts as much as a jailing: it is the moment a fugitive answered for the escape,
     * and without it the escape charge would stay outstanding for good - they would finish the
     * sentence and be arrested for it again at the gate.
     */
    private static boolean settlesEarlierCharges(@NotNull JailHistoryDto event) {
        return event.eventType() == JailHistoryDto.JailHistoryType.JAIL
                || event.eventType() == JailHistoryDto.JailHistoryType.RECAPTURE;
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
        return reasonsOf(outstandingEntries(record), _ -> true);
    }

    /** The trimmed reasons of the entries that match, in order, skipping those filed without one. */
    private static @NotNull List<String> reasonsOf(
            @NotNull Collection<WantedLevelHistoryEntryDto> entries,
            @NotNull Predicate<WantedLevelHistoryEntryDto> include
    ) {
        List<String> reasons = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : entries) {
            String reason = entry.reason();
            if (include.test(entry) && reason != null && !reason.isBlank()) {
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
     * The fine these charges add up to, in cents.
     *
     * @param charges the charges to add up
     * @return the total fine in cents, never negative
     */
    public static long fineCents(@NotNull Collection<WantedLevelHistoryEntryDto> charges) {
        long total = 0L;
        for (WantedLevelHistoryEntryDto charge : charges) {
            total += fineCentsOf(charge);
        }
        return total;
    }

    /**
     * What a fine for these charges is for: the reasons of the charges that carry one, oldest first,
     * duplicates kept as {@link #outstandingReasons} keeps them.
     *
     * @param charges the charges
     * @return the reasons joined by commas, or null when no fined charge has one
     */
    public static @Nullable String fineReason(@NotNull Collection<WantedLevelHistoryEntryDto> charges) {
        List<String> reasons = reasonsOf(charges, charge -> fineCentsOf(charge) > 0L);
        return reasons.isEmpty() ? null : String.join(", ", reasons);
    }

    /**
     * What one charge is fined, in cents.
     * <p>
     * Unlike its time, a charge with no fine of its own is not priced at some rate: it was filed
     * before charges carried fines, and billing it now would charge somebody for what they were
     * already jailed for under different rules.
     *
     * @param charge the charge
     * @return the fine in cents, never negative; zero for an entry that is not a charge or has no fine
     */
    public static long fineCentsOf(@NotNull WantedLevelHistoryEntryDto charge) {
        if (!charge.isCharge()) {
            return 0L;
        }
        return charge.fineCents().orElse(0L);
    }
}
