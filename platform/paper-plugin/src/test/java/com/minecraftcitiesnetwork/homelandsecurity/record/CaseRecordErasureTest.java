package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.AbstractCollection;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto.JailHistoryType;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveManagerImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What deleting a case takes off a player's record.
 * <p>
 * Everything here is somebody's criminal history being rewritten by hand, and it cannot be
 * recovered. A jailing wrongly taken is a served sentence for another crime erased; one wrongly left
 * is a record of time served for a crime that officially never happened.
 */
class CaseRecordErasureTest {

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    private static final UUID CASE = Players.named("case-murder-of-steve");
    private static final UUID OTHER_CASE = Players.named("case-murder-of-bob");

    private static final String OFFICER = Players.named("officer").toString();

    @Test
    @DisplayName("an outstanding case charge goes, and its points come off the level")
    void anOutstandingChargeGoes() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 2, CASE, 15, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 2_000, 2, 3, null, 4, "Trespass");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE, List.of(murder, trespass), List.of());

        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactly(murder.changeUuid());
        Assertions.assertThat(plan.wantedPointsToRemove()).isEqualTo(2);
        Assertions.assertThat(plan.chargesDeleted()).isEqualTo(1);
        Assertions.assertThat(plan.jailEntriesToDelete()).isEmpty();
    }

    @Test
    @DisplayName("a jailing only for the case goes with its release and the wanted clear it wrote")
    void aJailingOnlyForTheCaseGoes() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
        JailHistoryDto released = jail("released", JailHistoryType.RELEASE, T0 + 90_000, "system:expiry", "Sentence served");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, custodyClear), List.of(jailed, released));

        Assertions.assertThat(plan.jailEntriesToDelete()).containsExactlyInAnyOrder(jailed.changeUuid(), released.changeUuid());
        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactlyInAnyOrder(murder.changeUuid(), custodyClear.changeUuid());
        Assertions.assertThat(plan.jailingsDeleted()).isEqualTo(1);
        Assertions.assertThat(plan.wantedPointsToRemove())
                .as("the jailing already settled the murder, so it is no longer on the level")
                .isZero();
        Assertions.assertThat(plan.keptJailings()).isEmpty();
    }

    @Test
    @DisplayName("a jailing that also answered for another charge stays, with the case's reason and minutes to take off")
    void aMixedJailingStays() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 2_000, 1, 2, null, 4, "Trespass");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve | Trespass");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_001, 2, OFFICER, "Murder of Steve | Trespass");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, trespass, custodyClear), List.of(jailed));

        Assertions.assertThat(plan.jailEntriesToDelete()).isEmpty();
        Assertions.assertThat(plan.wantedEntriesToDelete())
                .as("the charge goes; the trespass and the clear that settled it stay")
                .containsExactly(murder.changeUuid());
        Assertions.assertThat(plan.keptJailings()).singleElement().satisfies(kept -> {
            Assertions.assertThat(kept.jailing().changeUuid()).isEqualTo(jailed.changeUuid());
            Assertions.assertThat(kept.reasonsToStrip()).containsExactly("Murder of Steve");
            Assertions.assertThat(kept.minutesToRemove()).isEqualTo(15);
        });
    }

    @Test
    @DisplayName("a mixed jailing loses no time for a case charge that had none of its own")
    void anUntimedCaseChargeTakesNoTime() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, null, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 2_000, 1, 2, null, 4, "Trespass");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve | Trespass");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE, List.of(murder, trespass), List.of(jailed));

        Assertions.assertThat(plan.keptJailings()).singleElement()
                .extracting(CaseRecordErasure.KeptJailing::minutesToRemove)
                .isEqualTo(0L);
    }

    @Test
    @DisplayName("escaping a deleted jailing goes too: the escape charge, the recapture, and a later jailing only for the escape")
    void theEscapeOfADeletedJailingGoes() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto escape = History.entry(Players.named("escape"), Players.ALICE, T0 + 20_000, 0, 1,
                FugitiveManagerImp.ESCAPE_ACTOR, "Escaped custody", null, null, 0, null, OptionalLong.empty());
        JailHistoryDto released = jail("released", JailHistoryType.RELEASE, T0 + 30_000, "system:expiry", "Sentence served");
        // Freed while still wanted for the escape, then jailed again for it alone.
        JailHistoryDto jailedForEscape = jail("jailed-escape", JailHistoryType.JAIL, T0 + 60_000, OFFICER, "Escaped custody");
        WantedLevelHistoryEntryDto custodyForEscape = clear("custody-escape", T0 + 60_000, 1, OFFICER, "Escaped custody");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, custody, escape, custodyForEscape),
                List.of(jailed, released, jailedForEscape));

        Assertions.assertThat(plan.jailEntriesToDelete())
                .containsExactlyInAnyOrder(jailed.changeUuid(), released.changeUuid(), jailedForEscape.changeUuid());
        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactlyInAnyOrder(
                murder.changeUuid(), custody.changeUuid(), escape.changeUuid(), custodyForEscape.changeUuid());
        Assertions.assertThat(plan.jailingsDeleted()).isEqualTo(2);
    }

    @Test
    @DisplayName("a recapture into a deleted jailing goes with the wanted clear it wrote")
    void aRecaptureIntoADeletedJailingGoes() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto escape = History.entry(Players.named("escape"), Players.ALICE, T0 + 20_000, 0, 1,
                FugitiveManagerImp.ESCAPE_ACTOR, "Escaped custody", null, null, 0, null, OptionalLong.empty());
        JailHistoryDto recaptured = jail("recaptured", JailHistoryType.RECAPTURE, T0 + 40_000, "system:recapture", "Died at large");
        WantedLevelHistoryEntryDto recaptureClear = clear("recapture-clear", T0 + 40_000, 1, "system:recapture", "Died at large");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, custody, escape, recaptureClear), List.of(jailed, recaptured));

        Assertions.assertThat(plan.jailEntriesToDelete()).containsExactlyInAnyOrder(jailed.changeUuid(), recaptured.changeUuid());
        Assertions.assertThat(plan.wantedEntriesToDelete()).contains(escape.changeUuid(), recaptureClear.changeUuid());
    }

    @Test
    @DisplayName("another case's jailing is left entirely alone")
    void anotherCasesJailingIsUntouched() {
        WantedLevelHistoryEntryDto otherMurder = charge("other", T0 + 1_000, 0, 1, OTHER_CASE, 15, "Murder of Bob");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Bob");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Bob");
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 9_000, 0, 1, CASE, 15, "Murder of Steve");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(otherMurder, custody, murder), List.of(jailed));

        Assertions.assertThat(plan.jailEntriesToDelete()).isEmpty();
        Assertions.assertThat(plan.keptJailings()).isEmpty();
        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactly(murder.changeUuid());
        Assertions.assertThat(plan.wantedPointsToRemove()).isEqualTo(1);
    }

    @Test
    @DisplayName("a removal that named a case charge goes with it")
    void aRemovalOfACaseChargeGoes() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 2_000, 1, 2, null, 4, "Trespass");
        WantedLevelHistoryEntryDto removal = History.entry(Players.named("removal"), Players.ALICE, T0 + 3_000, 2, 1,
                "player:Sergeant", "wrong suspect", CASE, null, null, murder.changeUuid(), OptionalLong.empty());

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE, List.of(murder, trespass, removal), List.of());

        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactlyInAnyOrder(murder.changeUuid(), removal.changeUuid());
        Assertions.assertThat(plan.wantedPointsToRemove())
                .as("the removal already took the murder's point off")
                .isZero();
    }

    @Test
    @DisplayName("a record the case never touched plans nothing")
    void anUntouchedRecordPlansNothing() {
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 2_000, 0, 1, null, 4, "Trespass");

        Assertions.assertThat(CaseRecordErasure.plan(CASE, Players.ALICE, List.of(trespass), List.of()).isEmpty()).isTrue();
    }

    @Test
    @DisplayName("deleting a served charge takes the jailing that answered only for it")
    void deletingAServedChargeTakesItsJailing() {
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 1_000, 0, 1, null, 4, "Trespass");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Trespass");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Trespass");
        WantedLevelHistoryEntryDto assault = charge("assault", T0 + 9_000, 0, 2, null, 20, "Assault");

        CaseRecordErasure.Plan plan = CaseRecordErasure.planForCharges(Set.of(trespass.changeUuid()), Players.ALICE,
                List.of(trespass, custody, assault), List.of(jailed));

        Assertions.assertThat(plan.jailEntriesToDelete()).containsExactly(jailed.changeUuid());
        Assertions.assertThat(plan.wantedEntriesToDelete()).containsExactlyInAnyOrder(trespass.changeUuid(), custody.changeUuid());
        Assertions.assertThat(plan.wantedPointsToRemove()).as("the trespass was already served").isZero();
    }

    @Test
    @DisplayName("deleting one of two charges a jailing answered for keeps the jailing and takes the charge's part")
    void deletingOneOfTwoChargesKeepsTheJailing() {
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 1_000, 0, 1, null, 4, "Trespass");
        WantedLevelHistoryEntryDto assault = charge("assault", T0 + 2_000, 1, 2, null, 20, "Assault");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Trespass | Assault");

        CaseRecordErasure.Plan plan = CaseRecordErasure.planForCharges(Set.of(assault.changeUuid()), Players.ALICE,
                List.of(trespass, assault), List.of(jailed));

        Assertions.assertThat(plan.jailEntriesToDelete()).isEmpty();
        Assertions.assertThat(plan.keptJailings()).singleElement().satisfies(kept -> {
            Assertions.assertThat(kept.reasonsToStrip()).containsExactly("Assault");
            Assertions.assertThat(kept.minutesToRemove()).isEqualTo(20);
        });
    }

    @Test
    @DisplayName("an id that is not a charge on the record plans nothing")
    void aNonChargePlansNothing() {
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 1_000, 0, 1, null, 4, "Trespass");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Trespass");

        Assertions.assertThat(CaseRecordErasure.planForCharges(Set.of(custody.changeUuid(), Players.named("nobody")), Players.ALICE,
                List.of(trespass, custody), List.of()).isEmpty()).isTrue();
    }

    @Test
    @DisplayName("a plan that erases nothing does not read the jail history")
    void aPlanErasingNothingReadsNoJailHistory() {
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 1_000, 0, 1, null, 4, "Trespass");
        WantedLevelHistoryEntryDto custody = clear("custody", T0 + 5_000, 1, OFFICER, "Trespass");
        Collection<JailHistoryDto> unreadable = new AbstractCollection<>() {
            @Override
            public Iterator<JailHistoryDto> iterator() {
                throw new AssertionError("the jail history was read");
            }

            @Override
            public int size() {
                throw new AssertionError("the jail history was read");
            }
        };

        CaseRecordErasure.Plan plan = CaseRecordErasure.planForCharges(Set.of(custody.changeUuid()), Players.ALICE,
                List.of(trespass, custody), unreadable);

        Assertions.assertThat(plan.isEmpty()).isTrue();
        Assertions.assertThat(plan.criminal()).isEqualTo(Players.ALICE);
        Assertions.assertThat(plan.chargesDeleted()).isZero();
        Assertions.assertThat(plan.wantedPointsToRemove()).isZero();
        Assertions.assertThat(plan.fineCentsCancelled()).isZero();
    }

    @Test
    @DisplayName("stripping a reason takes one separator with it, from either side")
    void strippingTakesOneSeparator() {
        Assertions.assertThat(CaseRecordErasure.stripReasons(
                "Detained: Murder of Steve | Trespass", List.of("Murder of Steve"), " | ").reason())
                .isEqualTo("Detained: Trespass");
        Assertions.assertThat(CaseRecordErasure.stripReasons(
                "Detained: Trespass | Murder of Steve", List.of("Murder of Steve"), " | ").reason())
                .isEqualTo("Detained: Trespass");
    }

    @Test
    @DisplayName("a reason an officer rewrote is left alone and counted as not found")
    void aRewrittenReasonIsLeftAlone() {
        CaseRecordErasure.StrippedReason stripped = CaseRecordErasure.stripReasons(
                "Shot a man at the bank, also trespassing", List.of("Murder of Steve"), " | ");

        Assertions.assertThat(stripped.reason()).isEqualTo("Shot a man at the bank, also trespassing");
        Assertions.assertThat(stripped.notFound()).isEqualTo(1);
    }

    @Test
    @DisplayName("a kept jailing takes off only the case's fines, and the plan counts only fines already levied")
    void aMixedJailingTakesOffOnlyTheCaseFines() {
        WantedLevelHistoryEntryDto murder = finedCharge("murder", T0 + 1_000, 0, 1, CASE, 25_000L, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = finedCharge("trespass", T0 + 2_000, 1, 2, null, 700L, "Trespass");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve | Trespass");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_001, 2, OFFICER, "Murder of Steve | Trespass");
        // Filed after the jailing, so never fined: erasing it cancels nothing.
        WantedLevelHistoryEntryDto later = finedCharge("later", T0 + 9_000, 0, 1, CASE, 3_300L, "Perjury");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, trespass, custodyClear, later), List.of(jailed));

        Assertions.assertThat(plan.keptJailings()).singleElement()
                .extracting(CaseRecordErasure.KeptJailing::fineCentsToRemove)
                .isEqualTo(25_000L);
        Assertions.assertThat(plan.fineCentsCancelled()).isEqualTo(25_000L);
    }

    @Test
    @DisplayName("a jailing erased whole counts every fine it levied, the escape's included")
    void aWholeJailingCountsEveryFine() {
        WantedLevelHistoryEntryDto murder = finedCharge("murder", T0 + 1_000, 0, 1, CASE, 25_000L, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_001, 1, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto escape = History.entry(Players.named("escape"), Players.ALICE, T0 + 20_000, 0, 1,
                FugitiveManagerImp.ESCAPE_ACTOR, "Escaped custody", null, null, 0, null, OptionalLong.of(4_400L));
        JailHistoryDto recaptured = jail("recaptured", JailHistoryType.RECAPTURE, T0 + 40_000, "system:recapture", "Died at large");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, custodyClear, escape), List.of(jailed, recaptured));

        Assertions.assertThat(plan.jailEntriesToDelete()).contains(jailed.changeUuid(), recaptured.changeUuid());
        Assertions.assertThat(plan.fineCentsCancelled()).isEqualTo(25_000L + 4_400L);
    }

    @Test
    @DisplayName("the plan names each charge it erases, and nothing that is not a charge")
    void thePlanNamesTheChargesItErases() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 9_000, 0, 2, null, 4, "Trespass");

        CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, Players.ALICE,
                List.of(murder, custodyClear, trespass), List.of(jailed));

        Assertions.assertThat(plan.chargesErased()).containsExactly(murder);
        Assertions.assertThat(plan.wantedEntriesToDelete()).contains(custodyClear.changeUuid());
    }

    @Test
    @DisplayName("erasing what a plan names leaves nothing for a second plan to erase")
    void aSecondPlanErasesNothing() {
        WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
        JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
        WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
        JailHistoryDto released = jail("released", JailHistoryType.RELEASE, T0 + 90_000, "system:expiry", "Sentence served");
        List<WantedLevelHistoryEntryDto> wanted = List.of(murder, custodyClear);
        List<JailHistoryDto> jail = List.of(jailed, released);

        CaseRecordErasure.Plan first = CaseRecordErasure.plan(CASE, Players.ALICE, wanted, jail);
        List<WantedLevelHistoryEntryDto> wantedAfter = wanted.stream()
                .filter(entry -> !first.wantedEntriesToDelete().contains(entry.changeUuid())).toList();
        List<JailHistoryDto> jailAfter = jail.stream()
                .filter(event -> !first.jailEntriesToDelete().contains(event.changeUuid())).toList();

        Assertions.assertThat(CaseRecordErasure.plan(CASE, Players.ALICE, wantedAfter, jailAfter).isEmpty()).isTrue();
        Assertions.assertThat(CaseRecordErasure.planForCharges(Set.of(murder.changeUuid()), Players.ALICE, wantedAfter, jailAfter)
                .isEmpty()).isTrue();
    }

    private static WantedLevelHistoryEntryDto finedCharge(
            String name, long at, int from, int to, UUID caseId, long fineCents, String reason) {
        return History.entry(Players.named(name), Players.ALICE, at, from, to, "player:Officer",
                reason, caseId, null, 10, null, OptionalLong.of(fineCents));
    }

    private static WantedLevelHistoryEntryDto charge(
            String name, long at, int from, int to, UUID caseId, Integer minutes, String reason) {
        return History.entry(Players.named(name), Players.ALICE, at, from, to, "system:case-solved",
                reason, caseId, null, minutes, null, OptionalLong.empty());
    }

    private static WantedLevelHistoryEntryDto clear(String name, long at, int from, String actor, String reason) {
        return History.entry(Players.named(name), Players.ALICE, at, from, 0, actor, reason, null, null, null, null, OptionalLong.empty());
    }

    private static JailHistoryDto jail(String name, JailHistoryType type, long at, String actor, String reason) {
        return History.jail(Players.named(name), Players.ALICE, type, at, actor, reason, "jail-a",
                type == JailHistoryType.JAIL ? 900_000L : null, null, null, null, null);
    }
}
