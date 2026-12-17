package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.assertj.core.api.Assertions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordErasure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What a void writes down before the eraser takes the charges off the records. The snapshot is
 * the only copy of them afterwards, so a field it drops is lost for good.
 */
class VoidSnapshotTest {

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    private static final UUID CASE = UUID.nameUUIDFromBytes("case".getBytes(StandardCharsets.UTF_8));
    private static final UUID ALICE = UUID.nameUUIDFromBytes("alice".getBytes(StandardCharsets.UTF_8));
    private static final UUID BOB = UUID.nameUUIDFromBytes("bob".getBytes(StandardCharsets.UTF_8));
    private static final UUID DHS = UUID.nameUUIDFromBytes("dhs".getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("the snapshot holds every charge each plan erases, every field carried over")
    void theSnapshotHoldsEveryErasedCharge() {
        WantedLevelHistoryEntryDto aliceMurder = charge(ALICE, T0 + 1_000, 1, 3, 15, 840_00L, "Murder of Steve");
        WantedLevelHistoryEntryDto bobAccessory = charge(BOB, T0 + 2_000, 0, 1, null, 0L, "Accessory");
        CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(List.of(
                plan(ALICE, aliceMurder, 1, 42_00L), plan(BOB, bobAccessory, 0, 0L)), 3);
        UUID voidUuid = UUID.nameUUIDFromBytes("void".getBytes(StandardCharsets.UTF_8));

        VoidSnapshot snapshot = VoidSnapshot.of(voidUuid, VoidKind.CASE, CASE, T0 + 500, DHS,
                "Bystanders", preview);

        Assertions.assertThat(snapshot.header()).isEqualTo(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0 + 500,
                DHS, "Bystanders", false, 2, Set.of(ALICE, BOB), 1, 3, 42_00L));
        Assertions.assertThat(snapshot.charges()).containsExactly(
                new VoidedCharge(aliceMurder.changeUuid(), ALICE, Optional.of(CASE), T0 + 1_000, 2, OptionalInt.of(15), 840_00L,
                        Optional.of("Murder of Steve"), Optional.empty(), Optional.empty()),
                new VoidedCharge(bobAccessory.changeUuid(), BOB, Optional.of(CASE), T0 + 2_000, 1, OptionalInt.empty(), 0L,
                        Optional.of("Accessory"), Optional.empty(), Optional.empty()));
    }

    @Test
    @DisplayName("a charge and its row convert both ways without losing a field")
    void aChargeRoundTripsThroughItsRow() {
        UUID voidUuid = UUID.nameUUIDFromBytes("void".getBytes(StandardCharsets.UTF_8));
        VoidedCharge charge = new VoidedCharge(UUID.nameUUIDFromBytes("c1".getBytes(StandardCharsets.UTF_8)),
                ALICE, Optional.of(CASE), T0 + 3, 2, OptionalInt.of(15), 840_00L, Optional.of("Murder"), Optional.of(BOB),
                Optional.of(new ChargeJudgement(31_000L, 0.75D, true, 7_000L)));
        VoidedCharge untimed = new VoidedCharge(UUID.nameUUIDFromBytes("c2".getBytes(StandardCharsets.UTF_8)),
                BOB, Optional.empty(), T0 + 7, 3, OptionalInt.empty(), 0L, Optional.empty(), Optional.empty(), Optional.empty());

        Assertions.assertThat(VoidedCharge.fromRow(charge.toRow(voidUuid))).isEqualTo(charge);
        Assertions.assertThat(VoidedCharge.fromRow(untimed.toRow(voidUuid))).isEqualTo(untimed);
        Assertions.assertThat(charge.toRow(voidUuid).voidUuid()).isEqualTo(voidUuid);
        Assertions.assertThat(untimed.toRow(voidUuid).fineCents()).isNull();
    }

    @Test
    @DisplayName("a void and its row convert both ways without losing a field")
    void aVoidRoundTripsThroughItsRow() {
        UUID caseVoidId = UUID.nameUUIDFromBytes("v1".getBytes(StandardCharsets.UTF_8));
        UUID handFiledId = UUID.nameUUIDFromBytes("v2".getBytes(StandardCharsets.UTF_8));
        RecordVoid caseVoid = new RecordVoid(caseVoidId, VoidKind.CASE, CASE, T0 + 11, DHS, "Bystanders", true,
                3, Set.of(ALICE, BOB), 2, 1, 42_00L);
        RecordVoid handFiled = new RecordVoid(handFiledId, VoidKind.CHARGE, T0 + 13, DHS, "Wrong player",
                false, 1, Set.of(BOB), 5, 4, 7_00L);
        List<VoidChargeHolderEntity> holders = List.of(
                new VoidChargeHolderEntity(caseVoidId, ALICE),
                new VoidChargeHolderEntity(handFiledId, BOB),
                new VoidChargeHolderEntity(caseVoidId, BOB),
                new VoidChargeHolderEntity(caseVoidId, ALICE));

        RecordVoidEntity row = caseVoid.toRow();

        Assertions.assertThat(row.voidKind()).isEqualTo("CASE");
        Assertions.assertThat(RecordVoid.fromRow(row, holders)).isEqualTo(caseVoid);
        Assertions.assertThat(RecordVoid.fromRow(handFiled.toRow(), holders)).isEqualTo(handFiled);
        Assertions.assertThat(handFiled.withRecordsErased()).isEqualTo(new RecordVoid(handFiledId, VoidKind.CHARGE,
                T0 + 13, DHS, "Wrong player", true, 1, Set.of(BOB), 5, 4, 7_00L));
    }

    @Test
    @DisplayName("every void reads back from the two tables, each with its own charges")
    void everyVoidReadsBackFromTwoTables() {
        UUID caseVoidId = UUID.nameUUIDFromBytes("v1".getBytes(StandardCharsets.UTF_8));
        UUID handFiledId = UUID.nameUUIDFromBytes("v2".getBytes(StandardCharsets.UTF_8));
        UUID emptyId = UUID.nameUUIDFromBytes("v3".getBytes(StandardCharsets.UTF_8));
        RecordVoid caseVoid = new RecordVoid(caseVoidId, VoidKind.CASE, CASE, T0 + 11, DHS, "Bystanders", true,
                3, Set.of(ALICE, BOB), 2, 1, 42_00L);
        RecordVoid handFiled = new RecordVoid(handFiledId, VoidKind.CHARGE, T0 + 13, DHS, "Wrong player",
                false, 1, Set.of(BOB), 5, 4, 7_00L);
        RecordVoid empty = new RecordVoid(emptyId, VoidKind.CASE, CASE, T0 + 17, DHS, "Nobody charged",
                true, 0, Set.of(), 0, 0, 0L);
        List<VoidChargeHolderEntity> holders = List.of(
                new VoidChargeHolderEntity(caseVoidId, ALICE),
                new VoidChargeHolderEntity(handFiledId, BOB),
                new VoidChargeHolderEntity(caseVoidId, BOB),
                new VoidChargeHolderEntity(caseVoidId, ALICE));

        Assertions.assertThat(RecordVoid.allFromRows(List.of(handFiled.toRow(), empty.toRow(), caseVoid.toRow()), holders))
                .containsExactly(handFiled, empty, caseVoid);
    }

    private static WantedLevelHistoryEntryDto charge(UUID criminal, long filedAt, int previous, int next,
            Integer minutes, long fineCents, String reason) {
        return History.entry(
                UUID.nameUUIDFromBytes((criminal + reason).getBytes(StandardCharsets.UTF_8)),
                criminal, filedAt, previous, next, "officer", reason, CASE, null, minutes, null,
                OptionalLong.of(fineCents));
    }

    private static CaseRecordErasure.Plan plan(UUID criminal, WantedLevelHistoryEntryDto charge,
            int jailings, long fines) {
        return new CaseRecordErasure.Plan(criminal, Set.of(charge.changeUuid()), List.of(charge), Set.of(),
                List.of(), charge.newWantedLevel() - charge.previousWantedLevel(), jailings, fines);
    }
}
