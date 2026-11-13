package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordErasure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Whether a void may run, and what a reinstated case comes back as.
 */
class VoidRulesTest {

    private static final long T0 = 1_712_345_678_000L;
    private static final UUID CASE = id("case");
    private static final UUID ALICE = id("alice");
    private static final UUID BOB = id("bob");
    private static final UUID DHS = id("dhs");

    @Test
    @DisplayName("a live case that is not voided may be voided")
    void aLiveCaseMayBeVoided() {
        assertThat(VoidRules.caseRefusal(true, false)).isEmpty();
    }

    @Test
    @DisplayName("a case is refused once voided, or when it is not the copy in play")
    void aCaseIsRefused() {
        assertThat(VoidRules.caseRefusal(false, true)).contains(VoidRefusal.ALREADY_VOIDED);
        assertThat(VoidRules.caseRefusal(true, true)).contains(VoidRefusal.ALREADY_VOIDED);
        assertThat(VoidRules.caseRefusal(false, false)).contains(VoidRefusal.CASE_NOT_LOADED);
    }

    @Test
    @DisplayName("a void needs a reason")
    void aVoidNeedsAReason() {
        assertThat(VoidRules.reasonRefusal("Bystanders")).isEmpty();
        assertThat(VoidRules.reasonRefusal("  ")).contains(VoidRefusal.REASON_BLANK);
        assertThat(VoidRules.reasonRefusal(null)).contains(VoidRefusal.REASON_BLANK);
    }

    @Test
    @DisplayName("a charge the preview erases may be voided; one it does not has nothing to take off")
    void aChargeNeedsSomethingToTakeOff() {
        WantedLevelHistoryEntryDto murder = charge(ALICE, T0 + 1_000, 1, 3, 15, 840_00L, "Murder of Steve");
        CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(List.of(plan(ALICE, murder)), 0);

        assertThat(VoidRules.chargeRefusal("Wrong suspect", preview, murder.changeUuid())).isEmpty();
        assertThat(VoidRules.chargeRefusal("Wrong suspect", preview, id("other"))).contains(VoidRefusal.NOTHING_TO_TAKE_OFF);
        assertThat(VoidRules.chargeRefusal("Wrong suspect", new CaseRecordEraser.Preview(List.of(), 0),
                murder.changeUuid())).contains(VoidRefusal.NOTHING_TO_TAKE_OFF);
        assertThat(VoidRules.chargeRefusal("", preview, murder.changeUuid())).contains(VoidRefusal.REASON_BLANK);
    }

    @Test
    @DisplayName("the charge is read off the preview with every field carried over")
    void theChargeIsReadOffThePreview() {
        WantedLevelHistoryEntryDto murder = charge(ALICE, T0 + 1_000, 1, 3, 15, 840_00L, "Murder of Steve");
        WantedLevelHistoryEntryDto accessory = charge(BOB, T0 + 2_000, 0, 1, null, 0L, "Accessory");
        CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(
                List.of(plan(ALICE, murder), plan(BOB, accessory)), 0);

        assertThat(VoidRules.chargeIn(preview, accessory.changeUuid())).contains(
                new VoidedCharge(accessory.changeUuid(), BOB, CASE, T0 + 2_000, 1, null, 0L, "Accessory"));
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = {"OPEN", "REPORTED", "NOT_REPORTED"})
    @DisplayName("a case whose status needs a scene comes back cold")
    void aSceneStatusComesBackCold(InvestigationStatus status) {
        assertThat(VoidRules.reinstatedStatus(status)).isEqualTo(InvestigationStatus.COLD);
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = {"SOLVED", "COLD", "SEARCHED"})
    @DisplayName("a case whose status needs no scene keeps it")
    void anotherStatusIsKept(InvestigationStatus status) {
        assertThat(VoidRules.reinstatedStatus(status)).isEqualTo(status);
    }

    @Test
    @DisplayName("a void that is gone refuses every action")
    void aGoneVoidRefusesEverything() {
        for (VoidRules.ReviewAction action : VoidRules.ReviewAction.values()) {
            assertThat(VoidRules.reviewRefusal(Optional.empty(), action)).contains(VoidRefusal.NOT_VOIDED);
        }
    }

    @Test
    @DisplayName("records are cleared only while not cleared; reinstate and delete wait until they are")
    void reviewWaitsForTheRecords() {
        RecordVoid uncleared = recordVoid(VoidKind.CASE, false);
        RecordVoid cleared = recordVoid(VoidKind.CASE, true);

        assertThat(VoidRules.reviewRefusal(Optional.of(uncleared), VoidRules.ReviewAction.CLEAR_RECORDS)).isEmpty();
        assertThat(VoidRules.reviewRefusal(Optional.of(cleared), VoidRules.ReviewAction.CLEAR_RECORDS))
                .contains(VoidRefusal.RECORDS_ALREADY_CLEARED);
        assertThat(VoidRules.reviewRefusal(Optional.of(uncleared), VoidRules.ReviewAction.REINSTATE))
                .contains(VoidRefusal.RECORDS_NOT_CLEARED);
        assertThat(VoidRules.reviewRefusal(Optional.of(cleared), VoidRules.ReviewAction.REINSTATE)).isEmpty();
        assertThat(VoidRules.reviewRefusal(Optional.of(uncleared), VoidRules.ReviewAction.DELETE_CASE))
                .contains(VoidRefusal.RECORDS_NOT_CLEARED);
        assertThat(VoidRules.reviewRefusal(Optional.of(cleared), VoidRules.ReviewAction.DELETE_CASE)).isEmpty();
    }

    @Test
    @DisplayName("a void is upheld once, and only once its records are cleared")
    void upholdWaitsForTheRecordsAndHappensOnce() {
        RecordVoid uncleared = recordVoid(VoidKind.CASE, false);
        RecordVoid cleared = recordVoid(VoidKind.CASE, true);
        RecordVoid upheld = cleared.withUpheld(T0 + 900, DHS);

        assertThat(VoidRules.reviewRefusal(Optional.of(uncleared), VoidRules.ReviewAction.UPHOLD))
                .contains(VoidRefusal.RECORDS_NOT_CLEARED);
        assertThat(VoidRules.reviewRefusal(Optional.of(cleared), VoidRules.ReviewAction.UPHOLD)).isEmpty();
        assertThat(VoidRules.reviewRefusal(Optional.of(upheld), VoidRules.ReviewAction.UPHOLD))
                .contains(VoidRefusal.ALREADY_UPHELD);
    }

    @Test
    @DisplayName("only a case void has a case to delete")
    void onlyACaseVoidDeletes() {
        assertThat(VoidRules.reviewRefusal(Optional.of(recordVoid(VoidKind.CHARGE, true)),
                VoidRules.ReviewAction.DELETE_CASE)).contains(VoidRefusal.NOT_A_CASE_VOID);
    }

    @Test
    @DisplayName("each player the charges were on is named once")
    void criminalsAreNamedOnce() {
        VoidedCharge first = new VoidedCharge(id("c1"), ALICE, CASE, T0 + 1, 1, 5, 0L, "A");
        VoidedCharge second = new VoidedCharge(id("c2"), BOB, CASE, T0 + 2, 2, 6, 0L, "B");
        VoidedCharge third = new VoidedCharge(id("c3"), ALICE, CASE, T0 + 3, 3, 7, 0L, "C");

        assertThat(VoidRules.criminals(List.of(first, second, third))).containsExactly(ALICE, BOB);
    }

    private static RecordVoid recordVoid(VoidKind kind, boolean recordsErased) {
        return new RecordVoid(id("void" + kind + recordsErased), kind, CASE, T0 + 500, DHS, "Bystanders",
                recordsErased, 1, Set.of(ALICE), 0, 0, 0L);
    }

    private static WantedLevelHistoryEntryDto charge(UUID criminal, long filedAt, int previous, int next,
            Integer minutes, long fineCents, String reason) {
        return new WantedLevelHistoryEntryDtoImp(
                UUID.nameUUIDFromBytes((criminal + reason).getBytes(StandardCharsets.UTF_8)),
                criminal, filedAt, previous, next, "officer", reason, CASE, null, minutes, null,
                OptionalLong.of(fineCents));
    }

    private static CaseRecordErasure.Plan plan(UUID criminal, WantedLevelHistoryEntryDto charge) {
        return new CaseRecordErasure.Plan(criminal, Set.of(charge.changeUuid()), List.of(charge), Set.of(),
                List.of(), charge.newWantedLevel() - charge.previousWantedLevel(), 0, 0L);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
