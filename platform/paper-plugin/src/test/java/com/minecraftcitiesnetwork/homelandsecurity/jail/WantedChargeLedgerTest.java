package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Which charges a player still answers for, and what they cost.
 * <p>
 * This is the list an officer's jail dialog and a surrender both add a sentence up from, so a charge
 * wrongly counted here is time served for nothing, and one wrongly dropped is a crime that cost none.
 */
class WantedChargeLedgerTest {

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    /** The jail dialog's rate for a charge with no time of its own. Distinct from every charge's minutes. */
    private static final int RATE = 7;

    private static final UUID MURDER = Players.named("charge-murder");
    private static final UUID TRESPASS = Players.named("charge-trespass");
    private static final UUID ASSAULT = Players.named("charge-assault");
    private static final UUID OLD_THEFT = Players.named("charge-old-theft");

    @Test
    @DisplayName("a charge with time adds its own minutes, whatever it is worth in points")
    void aTimedChargeAddsItsOwnMinutes() {
        WantedLevelHistoryEntryDto murder = charge(MURDER, T0 + 1_000, 0, 2, 15);

        Assertions.assertThat(WantedChargeLedger.sentenceMinutesOf(murder, RATE)).isEqualTo(15);
    }

    @Test
    @DisplayName("a charge from before charges had time is priced at points times the rate")
    void anUntimedChargeIsPricedAtTheRate() {
        WantedLevelHistoryEntryDto oldTheft = charge(OLD_THEFT, T0 + 1_000, 0, 3, null);

        Assertions.assertThat(WantedChargeLedger.sentenceMinutesOf(oldTheft, RATE)).isEqualTo(3 * RATE);
    }

    @Test
    @DisplayName("a charge filed with zero minutes adds no time, and is not priced at the rate")
    void aZeroMinuteChargeAddsNothing() {
        WantedLevelHistoryEntryDto escape = charge(ASSAULT, T0 + 1_000, 0, 1, 0);

        Assertions.assertThat(WantedChargeLedger.sentenceMinutesOf(escape, RATE)).isZero();
    }

    @Test
    @DisplayName("a reduction is not a charge and costs nothing")
    void aReductionCostsNothing() {
        WantedLevelHistoryEntryDto pardon = History.entry(
                Players.named("pardon"), Players.ALICE, T0 + 2_000, 3, 1, "admin:console", "pardon", null, null, 40, null, OptionalLong.empty());

        Assertions.assertThat(WantedChargeLedger.sentenceMinutesOf(pardon, RATE)).isZero();
    }

    @Test
    @DisplayName("the sentence is every outstanding charge added up, timed and untimed together")
    void theSentenceAddsUpEveryOutstandingCharge() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                charge(OLD_THEFT, T0 + 1_000, 0, 2, null),
                charge(MURDER, T0 + 2_000, 2, 3, 15),
                charge(TRESPASS, T0 + 3_000, 3, 4, 4));

        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(history, List.of());

        Assertions.assertThat(WantedChargeLedger.sentenceMinutes(outstanding, RATE)).isEqualTo(2 * RATE + 15 + 4);
    }

    @Test
    @DisplayName("a removed charge leaves the list and its time leaves the sentence; the others stay")
    void aRemovedChargeLeavesTheSentence() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                charge(MURDER, T0 + 1_000, 0, 1, 15),
                charge(TRESPASS, T0 + 2_000, 1, 3, 4),
                removal(Players.named("removal"), T0 + 3_000, 3, 2, MURDER));

        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(history, List.of());

        Assertions.assertThat(outstanding).extracting(WantedLevelHistoryEntryDto::changeUuid).containsExactly(TRESPASS);
        Assertions.assertThat(WantedChargeLedger.sentenceMinutes(outstanding, RATE)).isEqualTo(4);
    }

    @Test
    @DisplayName("a jailing answers for every charge filed before it")
    void aJailingSettlesEarlierCharges() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                charge(OLD_THEFT, T0 + 1_000, 0, 1, 30),
                charge(MURDER, T0 + 5_000, 0, 1, 15));
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 3_000, JailHistoryDto.JailHistoryType.JAIL));

        Assertions.assertThat(WantedChargeLedger.outstandingEntries(history, jailings))
                .extracting(WantedLevelHistoryEntryDto::changeUuid)
                .containsExactly(MURDER);
    }

    @Test
    @DisplayName("a recapture answers for what came before it, as a jailing does")
    void aRecaptureSettlesEarlierCharges() {
        List<WantedLevelHistoryEntryDto> history = List.of(charge(ASSAULT, T0 + 1_000, 0, 1, 20));
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 2_000, JailHistoryDto.JailHistoryType.RECAPTURE));

        Assertions.assertThat(WantedChargeLedger.outstandingEntries(history, jailings)).isEmpty();
    }

    @Test
    @DisplayName("a charge cleared to zero does not come back with the next one")
    void aClearedChargeDoesNotReturn() {
        // An admin clear leaves the charges in the history and the level at zero. Counted from the
        // last jailing alone, the cleared charge's thirty minutes would ride in on the next charge.
        List<WantedLevelHistoryEntryDto> history = List.of(
                charge(OLD_THEFT, T0 + 1_000, 0, 2, 30),
                History.entry(Players.named("clear"), Players.ALICE, T0 + 2_000, 2, 0,
                        "admin:console", "Admin wanted clear", null, null, null, null, OptionalLong.empty()),
                charge(TRESPASS, T0 + 3_000, 0, 1, 4));

        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(history, List.of());

        Assertions.assertThat(outstanding).extracting(WantedLevelHistoryEntryDto::changeUuid).containsExactly(TRESPASS);
        Assertions.assertThat(WantedChargeLedger.sentenceMinutes(outstanding, RATE)).isEqualTo(4);
    }

    @Test
    @DisplayName("outstanding charges come back oldest first, whatever order the history was loaded in")
    void outstandingChargesAreOldestFirst() {
        List<WantedLevelHistoryEntryDto> loadedOutOfOrder = List.of(
                charge(TRESPASS, T0 + 3_000, 2, 3, 4),
                charge(OLD_THEFT, T0 + 1_000, 0, 1, 30),
                charge(MURDER, T0 + 2_000, 1, 2, 15));

        Assertions.assertThat(WantedChargeLedger.outstandingEntries(loadedOutOfOrder, List.of()))
                .extracting(WantedLevelHistoryEntryDto::changeUuid)
                .containsExactly(OLD_THEFT, MURDER, TRESPASS);
    }

    @Test
    @DisplayName("a charge is fined its own amount, whatever it is worth in points")
    void aChargeIsFinedItsOwnAmount() {
        WantedLevelHistoryEntryDto murder = finedCharge(MURDER, T0 + 1_000, 0, 3, 25_050L);

        Assertions.assertThat(WantedChargeLedger.fineCentsOf(murder)).isEqualTo(25_050L);
    }

    @Test
    @DisplayName("a charge from before charges had fines costs nothing, and is not priced at any rate")
    void anUnfinedChargeCostsNothing() {
        WantedLevelHistoryEntryDto oldTheft = charge(OLD_THEFT, T0 + 1_000, 0, 3, 20);

        Assertions.assertThat(WantedChargeLedger.fineCentsOf(oldTheft)).isZero();
    }

    @Test
    @DisplayName("a reduction is fined nothing, even if a fine was somehow stored on it")
    void aReductionIsFinedNothing() {
        WantedLevelHistoryEntryDto pardon = History.entry(
                Players.named("pardon"), Players.ALICE, T0 + 2_000, 3, 1, "admin:console", "pardon", null, null, null, null, OptionalLong.of(9_900L));

        Assertions.assertThat(WantedChargeLedger.fineCentsOf(pardon)).isZero();
    }

    @Test
    @DisplayName("jailing levies the fines of exactly the outstanding charges")
    void theOutstandingFineIsTheOutstandingChargesOnly() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                // Settled by the jailing below: already answered for, so not fined again.
                finedCharge(OLD_THEFT, T0 + 1_000, 0, 1, 1_100L),
                finedCharge(MURDER, T0 + 3_000, 1, 2, 50_000L),
                finedCharge(TRESPASS, T0 + 4_000, 2, 3, 700L),
                finedCharge(ASSAULT, T0 + 5_000, 3, 4, 3_300L),
                // The trespass is taken back by name, so its fine goes with it.
                removal(Players.named("removal"), T0 + 6_000, 4, 3, TRESPASS));
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 2_000, JailHistoryDto.JailHistoryType.JAIL));

        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(history, jailings);

        Assertions.assertThat(WantedChargeLedger.fineCents(outstanding)).isEqualTo(50_000L + 3_300L);
    }

    @Test
    @DisplayName("a fine is for the charges that carry one, oldest first, and not for those that cost nothing")
    void aFineIsForItsFinedCharges() {
        List<WantedLevelHistoryEntryDto> outstanding = List.of(
                finedCharge(MURDER, T0 + 3_000, 0, 2, 50_000L),
                charge(OLD_THEFT, T0 + 4_000, 2, 3, 20),
                finedCharge(ASSAULT, T0 + 5_000, 3, 4, 3_300L));

        Assertions.assertThat(WantedChargeLedger.fineReason(outstanding))
                .contains("reason at " + (T0 + 3_000) + ", reason at " + (T0 + 5_000));
    }

    @Test
    @DisplayName("a fine whose charges give no reason has none, so the jailing's stands in")
    void aFineWithoutChargeReasonsHasNone() {
        WantedLevelHistoryEntryDto unexplained = History.entry(MURDER, Players.ALICE, T0 + 3_000, 0, 2,
                "player:Officer", "  ", null, null, 10, null, OptionalLong.of(50_000L));

        Assertions.assertThat(WantedChargeLedger.fineReason(List.of(unexplained, charge(OLD_THEFT, T0 + 4_000, 2, 3, 20))))
                .isEmpty();
    }

    @Test
    @DisplayName("a charge a jailing answered for reads as served, at that jailing")
    void aJailedChargeIsServed() {
        WantedLevelHistoryEntryDto murder = charge(MURDER, T0 + 1_000, 0, 1, 15);
        List<JailHistoryDto> jailings = List.of(
                jailEvent(T0 + 9_000, JailHistoryDto.JailHistoryType.JAIL),
                jailEvent(T0 + 4_000, JailHistoryDto.JailHistoryType.JAIL));

        WantedChargeLedger.ChargeOutcome outcome = WantedChargeLedger.outcomeOf(murder, List.of(murder), jailings);

        Assertions.assertThat(outcome.outcome()).isEqualTo(WantedChargeLedger.Outcome.SERVED);
        Assertions.assertThat(outcome.atEpochMs()).isEqualTo(T0 + 4_000);
    }

    @Test
    @DisplayName("a jailing's own clear at custody does not turn a served charge into a cleared one")
    void theCustodyClearIsPartOfTheJailing() {
        WantedLevelHistoryEntryDto murder = charge(MURDER, T0 + 1_000, 0, 1, 15);
        WantedLevelHistoryEntryDto custodyClear = History.entry(Players.named("custody"), Players.ALICE,
                T0 + 4_000, 1, 0, "player:Officer", "arrest", null, null, null, null, OptionalLong.empty());
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 4_000, JailHistoryDto.JailHistoryType.JAIL));

        Assertions.assertThat(WantedChargeLedger.outcomeOf(murder, List.of(murder, custodyClear), jailings).outcome())
                .isEqualTo(WantedChargeLedger.Outcome.SERVED);
    }

    @Test
    @DisplayName("a charge taken back by name reads as removed, naming the removal")
    void aRemovedChargeIsRemoved() {
        WantedLevelHistoryEntryDto murder = charge(MURDER, T0 + 1_000, 0, 1, 15);
        WantedLevelHistoryEntryDto removal = removal(Players.named("removal"), T0 + 3_000, 1, 0, MURDER);

        WantedChargeLedger.ChargeOutcome outcome = WantedChargeLedger.outcomeOf(murder, List.of(murder, removal), List.of());

        Assertions.assertThat(outcome.outcome()).isEqualTo(WantedChargeLedger.Outcome.REMOVED);
        Assertions.assertThat(outcome.atEpochMs()).isEqualTo(T0 + 3_000);
        Assertions.assertThat(outcome.by()).contains(removal);
    }

    @Test
    @DisplayName("a charge an admin cleared before any jailing reads as cleared")
    void aClearedChargeIsCleared() {
        WantedLevelHistoryEntryDto theft = charge(OLD_THEFT, T0 + 1_000, 0, 2, 30);
        WantedLevelHistoryEntryDto clear = History.entry(Players.named("clear"), Players.ALICE, T0 + 2_000, 2, 0,
                "admin:console", "Admin wanted clear", null, null, null, null, OptionalLong.empty());
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 5_000, JailHistoryDto.JailHistoryType.JAIL));

        WantedChargeLedger.ChargeOutcome outcome = WantedChargeLedger.outcomeOf(theft, List.of(theft, clear), jailings);

        Assertions.assertThat(outcome.outcome()).isEqualTo(WantedChargeLedger.Outcome.CLEARED);
        Assertions.assertThat(outcome.atEpochMs()).isEqualTo(T0 + 2_000);
    }

    @Test
    @DisplayName("past charges are every charge the outstanding list leaves out, oldest first, and no reductions")
    void pastChargesAreTheRest() {
        List<WantedLevelHistoryEntryDto> history = List.of(
                charge(OLD_THEFT, T0 + 1_000, 0, 1, 30),
                charge(MURDER, T0 + 5_000, 0, 1, 15),
                charge(TRESPASS, T0 + 6_000, 1, 2, 4),
                removal(Players.named("removal"), T0 + 7_000, 2, 1, TRESPASS),
                charge(ASSAULT, T0 + 8_000, 1, 2, 20));
        List<JailHistoryDto> jailings = List.of(jailEvent(T0 + 3_000, JailHistoryDto.JailHistoryType.JAIL));

        List<WantedLevelHistoryEntryDto> past = WantedChargeLedger.pastEntries(history, jailings);

        Assertions.assertThat(past).extracting(WantedLevelHistoryEntryDto::changeUuid).containsExactly(OLD_THEFT, TRESPASS);
        Assertions.assertThat(WantedChargeLedger.outstandingEntries(history, jailings))
                .extracting(WantedLevelHistoryEntryDto::changeUuid)
                .containsExactly(MURDER, ASSAULT);
        for (WantedLevelHistoryEntryDto charge : WantedChargeLedger.outstandingEntries(history, jailings)) {
            Assertions.assertThat(WantedChargeLedger.outcomeOf(charge, history, jailings).outcome())
                    .isEqualTo(WantedChargeLedger.Outcome.OUTSTANDING);
        }
    }

    private static WantedLevelHistoryEntryDto finedCharge(UUID id, long at, int from, int to, long fineCents) {
        return History.entry(id, Players.ALICE, at, from, to, "player:Officer",
                "reason at " + at, null, null, 10, null, OptionalLong.of(fineCents));
    }

    private static WantedLevelHistoryEntryDto charge(UUID id, long at, int from, int to, Integer minutes) {
        return History.entry(id, Players.ALICE, at, from, to, "system:case-solved",
                "reason at " + at, null, null, minutes, null, OptionalLong.empty());
    }

    private static WantedLevelHistoryEntryDto removal(UUID id, long at, int from, int to, UUID removes) {
        return History.entry(id, Players.ALICE, at, from, to, "player:Officer",
                "filed in error", null, null, null, removes, OptionalLong.empty());
    }

    private static JailHistoryDto jailEvent(long at, JailHistoryDto.JailHistoryType type) {
        return History.jail(Players.named("jail-" + at), Players.ALICE, type, at, "player:Officer", "arrest",
                "jail-a", 600_000L, null, null, null, null);
    }
}
