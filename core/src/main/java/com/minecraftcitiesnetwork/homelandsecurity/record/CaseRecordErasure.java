package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Works out what deleting a case - or deleting one charge by hand - takes off one player's record,
 * so the crime reads as never having happened.
 * <p>
 * The wanted side is direct: every entry carrying the case's id goes, which is its charges and the
 * removals that named them.
 * <p>
 * The jail side is not, because a jailing is stored against no case. It answers for every charge
 * outstanding when it happened - the charge ledger's rule - so a jailing is the case's only when
 * everything it answered for was. Such a jailing goes with its release, its recaptures, the wanted
 * clear it wrote at custody, and the escape charges filed while it ran; those escape charges then
 * count as the case's too, so a jailing that answered only for them goes as well.
 * <p>
 * A jailing that also answered for something else stays: the other crimes were still served. It
 * is returned as a {@link KeptJailing}, with the case's reasons to strip from its text and the
 * case's own minutes to take off its sentence.
 * <p>
 * Pure: it reads the history it is given and changes nothing, so a preview and the deletion itself
 * cannot disagree about what goes.
 */
public final class CaseRecordErasure {

    private CaseRecordErasure() {
    }

    /**
     * What deleting a case takes off one player's record.
     *
     * @param criminal                 whose record this is
     * @param wantedEntriesToDelete    the {@code changeUuid} of every wanted entry to delete
     * @param chargesErased            every charge among those entries, oldest first: the escape
     *                                 charges taken with a jailing included, the custody clears and
     *                                 removals not
     * @param jailEntriesToDelete     the {@code changeUuid} of every jail, recapture and release row to delete
     * @param keptJailings             jailings that also answered for other charges, with what to take off them
     * @param wantedPointsToRemove     points to take off the current wanted level: the deleted charges still outstanding
     * @param jailingsDeleted          how many of the deleted jail rows were jailings
     * @param fineCentsCancelled       the fines of the deleted charges a jailing already levied, in
     *                                 cents: the most the erasure can cancel or refund. Charges still
     *                                 outstanding were never fined, so they are not counted
     */
    public record Plan(
            @NotNull UUID criminal,
            @NotNull Set<UUID> wantedEntriesToDelete,
            @NotNull List<WantedLevelHistoryEntryDto> chargesErased,
            @NotNull Set<UUID> jailEntriesToDelete,
            @NotNull List<KeptJailing> keptJailings,
            int wantedPointsToRemove,
            int jailingsDeleted,
            long fineCentsCancelled
    ) {

        public Plan {
            wantedEntriesToDelete = Set.copyOf(wantedEntriesToDelete);
            chargesErased = List.copyOf(chargesErased);
            jailEntriesToDelete = Set.copyOf(jailEntriesToDelete);
            keptJailings = List.copyOf(keptJailings);
        }

        /** How many of the deleted wanted entries were charges. */
        public int chargesDeleted() {
            return chargesErased.size();
        }

        /** Whether the case left nothing on this record. */
        public boolean isEmpty() {
            return wantedEntriesToDelete.isEmpty() && jailEntriesToDelete.isEmpty() && keptJailings.isEmpty();
        }
    }

    /**
     * A jailing that stays because it also answered for other charges.
     *
     * @param jailing         the jailing
     * @param reasonsToStrip  the reasons of the case's charges it answered for, to take out of its reason
     * @param minutesToRemove the case charges' own minutes, to take off its sentence; charges with no
     *                        time of their own add nothing here
     * @param fineCentsToRemove the case charges' fines, to take off the fine the jailing levied
     */
    public record KeptJailing(
            @NotNull JailHistoryDto jailing,
            @NotNull List<String> reasonsToStrip,
            long minutesToRemove,
            long fineCentsToRemove
    ) {

        public KeptJailing {
            reasonsToStrip = List.copyOf(reasonsToStrip);
        }
    }

    /**
     * Plans the erasure of one case from one player's record.
     *
     * @param caseId        the case being deleted
     * @param criminal      whose record this is
     * @param wantedHistory every wanted entry on the record, in any order
     * @param jailHistory   every jail event on the record, in any order
     * @return what goes and what stays
     */
    public static @NotNull Plan plan(
            @NotNull UUID caseId,
            @NotNull UUID criminal,
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        Set<UUID> owned = new HashSet<>();
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (entry.investigationUniqueIdentifier().filter(caseId::equals).isPresent()) {
                owned.add(entry.changeUuid());
            }
        }
        return planErasing(owned, criminal, wantedHistory, jailHistory);
    }

    /**
     * Plans the erasure of particular charges from one player's record, by the same rule a deleted
     * case goes by: what they alone led to goes with them, and what they shared stays amended.
     *
     * @param chargeIds     the {@code changeUuid} of each charge to erase; anything that is not a
     *                      charge on this record is ignored
     * @param criminal      whose record this is
     * @param wantedHistory every wanted entry on the record, in any order
     * @param jailHistory   every jail event on the record, in any order
     * @return what goes and what stays
     */
    public static @NotNull Plan planForCharges(
            @NotNull Set<UUID> chargeIds,
            @NotNull UUID criminal,
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        Set<UUID> owned = new HashSet<>();
        for (WantedLevelHistoryEntryDto entry : wantedHistory) {
            if (entry.isCharge() && chargeIds.contains(entry.changeUuid())) {
                owned.add(entry.changeUuid());
            }
        }
        return planErasing(owned, criminal, wantedHistory, jailHistory);
    }

    /** The releases and recaptures inside one jailing's span: they go with it. */
    private static @NotNull List<JailHistoryDto> releasesAndRecaptures(@NotNull List<JailHistoryDto> jail, long at, long spanEnd) {
        return jail.stream()
                .filter(event -> event.eventAtEpochMs() > at && event.eventAtEpochMs() < spanEnd)
                .filter(event -> event.eventType() == JailHistoryDto.JailHistoryType.RELEASE
                        || event.eventType() == JailHistoryDto.JailHistoryType.RECAPTURE)
                .toList();
    }

    /** The charges the escape from one jailing filed, inside its span. */
    private static @NotNull List<UUID> escapeCharges(@NotNull List<WantedLevelHistoryEntryDto> wanted, long at, long spanEnd) {
        return wanted.stream()
                .filter(entry -> entry.isCharge() && entry.changedAtEpochMs() > at && entry.changedAtEpochMs() < spanEnd
                        && entry.actorIdentifier().filter(FugitiveManagerImp.ESCAPE_ACTOR::equals).isPresent())
                .map(WantedLevelHistoryEntryDto::changeUuid)
                .toList();
    }

    /**
     * The rule itself, starting from the entries being erased. Grows that set as it goes: the escape
     * charges of an erased jailing, and the removals naming anything erased.
     */
    private static @NotNull Plan planErasing(
            @NotNull Set<UUID> owned,
            @NotNull UUID criminal,
            @NotNull Collection<WantedLevelHistoryEntryDto> wantedHistory,
            @NotNull Collection<JailHistoryDto> jailHistory
    ) {
        if (owned.isEmpty()) {
            // Nothing erased leads to nothing else, so there is no history to walk.
            return new Plan(criminal, Set.of(), List.of(), Set.of(), List.of(), 0, 0, 0L);
        }

        List<WantedLevelHistoryEntryDto> wanted = new ArrayList<>(wantedHistory);
        wanted.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs));
        List<JailHistoryDto> jail = new ArrayList<>(jailHistory);
        jail.sort(Comparator.comparingLong(JailHistoryDto::eventAtEpochMs));

        Set<UUID> custodyClears = new HashSet<>();
        Set<UUID> jailToDelete = new HashSet<>();
        List<KeptJailing> kept = new ArrayList<>();

        for (int i = 0; i < jail.size(); i++) {
            JailHistoryDto jailing = jail.get(i);
            if (jailing.eventType() != JailHistoryDto.JailHistoryType.JAIL) {
                continue;
            }

            long at = jailing.eventAtEpochMs();
            List<WantedLevelHistoryEntryDto> answeredFor = answeredFor(wanted, jail, at);
            List<WantedLevelHistoryEntryDto> ownedAnsweredFor = answeredFor.stream()
                    .filter(charge -> owned.contains(charge.changeUuid()))
                    .toList();
            if (ownedAnsweredFor.isEmpty()) {
                continue; // nothing of the case in it
            }

            if (ownedAnsweredFor.size() < answeredFor.size()) {
                kept.add(keptJailing(jailing, ownedAnsweredFor));
                continue;
            }

            long spanEnd = nextJailingAt(jail, i);
            jailToDelete.add(jailing.changeUuid());
            custodyClear(wanted, jailing, spanEnd).ifPresent(clear -> custodyClears.add(clear.changeUuid()));

            // Its releases and recaptures go with it, and the custody a recapture started.
            List<JailHistoryDto> inSpan = releasesAndRecaptures(jail, at, spanEnd);
            inSpan.forEach(event -> jailToDelete.add(event.changeUuid()));
            inSpan.stream()
                    .filter(event -> event.eventType() == JailHistoryDto.JailHistoryType.RECAPTURE)
                    .flatMap(event -> custodyClear(wanted, event, spanEnd).stream())
                    .forEach(clear -> custodyClears.add(clear.changeUuid()));

            // Escaping this jailing is part of it. Owned from here, so a later jailing that answered
            // only for the escape goes too.
            owned.addAll(escapeCharges(wanted, at, spanEnd));
        }

        // Removals of an owned charge go with it: an escape charge taken back names it, and carries
        // no case id of its own.
        for (WantedLevelHistoryEntryDto entry : wanted) {
            if (entry.removesChangeUuid().filter(owned::contains).isPresent()) {
                owned.add(entry.changeUuid());
            }
        }

        Set<UUID> wantedToDelete = new HashSet<>(owned);
        wantedToDelete.addAll(custodyClears);

        int pointsToRemove = 0;
        Set<UUID> outstanding = new HashSet<>();
        for (WantedLevelHistoryEntryDto charge : WantedChargeLedger.outstandingEntries(wanted, jail)) {
            outstanding.add(charge.changeUuid());
            if (wantedToDelete.contains(charge.changeUuid())) {
                pointsToRemove += charge.newWantedLevel() - charge.previousWantedLevel();
            }
        }

        // A charge somebody was jailed for had its fine levied then; one still outstanding has not.
        long fineCentsCancelled = 0L;
        for (WantedLevelHistoryEntryDto entry : wanted) {
            if (wantedToDelete.contains(entry.changeUuid()) && !outstanding.contains(entry.changeUuid())) {
                fineCentsCancelled += WantedChargeLedger.fineCentsOf(entry);
            }
        }

        List<WantedLevelHistoryEntryDto> chargesErased = wanted.stream()
                .filter(entry -> entry.isCharge() && wantedToDelete.contains(entry.changeUuid()))
                .toList();
        int jailingsDeleted = (int) jail.stream()
                .filter(event -> event.eventType() == JailHistoryDto.JailHistoryType.JAIL
                        && jailToDelete.contains(event.changeUuid()))
                .count();

        return new Plan(criminal, wantedToDelete, chargesErased, jailToDelete, kept, pointsToRemove, jailingsDeleted,
                fineCentsCancelled);
    }

    /**
     * Takes the case's reasons out of a jailing's reason, the way the jail dialog joined them in.
     * <p>
     * Best effort, because the reason is text an officer could rewrite. A reason found is removed
     * together with one separator beside it; one not found is left alone, since guessing at what an
     * officer typed could cut out the wrong words.
     *
     * @param jailReason     the jailing's reason
     * @param reasonsToStrip the reasons to take out
     * @param separator      what the jail dialog puts between reasons
     * @return the reason without them, and how many could not be found
     */
    public static @NotNull StrippedReason stripReasons(
            @NotNull String jailReason,
            @NotNull List<String> reasonsToStrip,
            @NotNull String separator
    ) {
        String result = jailReason;
        int notFound = 0;

        for (String reason : reasonsToStrip) {
            String target = reason.trim();
            if (target.isEmpty()) {
                continue;
            }

            int index = result.indexOf(target);
            if (index < 0) {
                notFound++;
                continue;
            }

            int start = index;
            int end = index + target.length();
            if (!separator.isEmpty() && result.startsWith(separator, end)) {
                end += separator.length();
            } else if (!separator.isEmpty() && start >= separator.length()
                    && result.startsWith(separator, start - separator.length())) {
                start -= separator.length();
            }
            result = result.substring(0, start) + result.substring(end);
        }

        return new StrippedReason(result, notFound);
    }

    /**
     * A jailing reason with the case's reasons taken out.
     *
     * @param reason   the reason that is left
     * @param notFound how many of the case's reasons were not in the text word for word
     */
    public record StrippedReason(@NotNull String reason, int notFound) {
    }

    /** The charges outstanding just before a jailing: what it answered for. */
    private static @NotNull List<WantedLevelHistoryEntryDto> answeredFor(
            @NotNull List<WantedLevelHistoryEntryDto> wanted,
            @NotNull List<JailHistoryDto> jail,
            long jailedAt
    ) {
        // Strictly before: the wanted clear a jailing writes at custody can share its millisecond,
        // and counted in it would settle everything the jailing is meant to be answering for.
        return WantedChargeLedger.outstandingEntries(
                wanted.stream().filter(entry -> entry.changedAtEpochMs() < jailedAt).toList(),
                jail.stream().filter(event -> event.eventAtEpochMs() < jailedAt).toList());
    }

    private static long nextJailingAt(@NotNull List<JailHistoryDto> jail, int index) {
        for (int i = index + 1; i < jail.size(); i++) {
            if (jail.get(i).eventType() == JailHistoryDto.JailHistoryType.JAIL) {
                return jail.get(i).eventAtEpochMs();
            }
        }
        return Long.MAX_VALUE;
    }

    /**
     * The wanted clear a jailing or recapture wrote when the player went into custody: the first
     * entry to zero since it, filed by the same actor for the same reason.
     */
    private static @NotNull Optional<WantedLevelHistoryEntryDto> custodyClear(
            @NotNull List<WantedLevelHistoryEntryDto> wanted,
            @NotNull JailHistoryDto event,
            long before
    ) {
        return wanted.stream()
                .filter(entry -> !entry.isCharge()
                        && entry.removesChangeUuid().isEmpty()
                        && entry.newWantedLevel() == 0
                        && entry.changedAtEpochMs() >= event.eventAtEpochMs()
                        && entry.changedAtEpochMs() < before
                        && Objects.equals(entry.actorIdentifier(), event.actorIdentifier())
                        && Objects.equals(entry.reason(), event.reason()))
                .findFirst();
    }

    private static @NotNull KeptJailing keptJailing(
            @NotNull JailHistoryDto jailing,
            @NotNull List<WantedLevelHistoryEntryDto> caseCharges
    ) {
        List<String> reasons = new ArrayList<>();
        long minutes = 0L;
        long fineCents = 0L;
        for (WantedLevelHistoryEntryDto charge : caseCharges) {
            charge.reason().filter(reason -> !reason.isBlank()).ifPresent(reason -> reasons.add(reason.trim()));
            if (charge.sentenceMinutes().isPresent()) {
                minutes += Math.max(0, charge.sentenceMinutes().getAsInt());
            }
            fineCents += WantedChargeLedger.fineCentsOf(charge);
        }
        return new KeptJailing(jailing, reasons, minutes, fineCents);
    }
}
