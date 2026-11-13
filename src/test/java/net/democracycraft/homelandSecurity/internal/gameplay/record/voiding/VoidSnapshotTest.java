package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordErasure;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.VoidChargeHolderRow;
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

        assertThat(snapshot.header()).isEqualTo(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0 + 500,
                DHS, "Bystanders", false, 2, Set.of(ALICE, BOB), 1, 3, 42_00L));
        assertThat(snapshot.charges()).containsExactly(
                new VoidedCharge(aliceMurder.changeUuid(), ALICE, CASE, T0 + 1_000, 2, 15, 840_00L,
                        "Murder of Steve"),
                new VoidedCharge(bobAccessory.changeUuid(), BOB, CASE, T0 + 2_000, 1, null, 0L, "Accessory"));
    }

    @Test
    @DisplayName("a charge and its row convert both ways without losing a field")
    void aChargeRoundTripsThroughItsRow() {
        UUID voidUuid = UUID.nameUUIDFromBytes("void".getBytes(StandardCharsets.UTF_8));
        VoidedCharge charge = new VoidedCharge(UUID.nameUUIDFromBytes("c1".getBytes(StandardCharsets.UTF_8)),
                ALICE, CASE, T0 + 3, 2, 15, 840_00L, "Murder");
        VoidedCharge untimed = new VoidedCharge(UUID.nameUUIDFromBytes("c2".getBytes(StandardCharsets.UTF_8)),
                BOB, null, T0 + 7, 3, null, 0L, null);

        assertThat(VoidedCharge.fromRow(charge.toRow(voidUuid))).isEqualTo(charge);
        assertThat(VoidedCharge.fromRow(untimed.toRow(voidUuid))).isEqualTo(untimed);
        assertThat(charge.toRow(voidUuid).voidUuid()).isEqualTo(voidUuid);
        assertThat(untimed.toRow(voidUuid).fineCents()).isNull();
    }

    @Test
    @DisplayName("a void and its row convert both ways without losing a field")
    void aVoidRoundTripsThroughItsRow() {
        UUID caseVoidId = UUID.nameUUIDFromBytes("v1".getBytes(StandardCharsets.UTF_8));
        UUID handFiledId = UUID.nameUUIDFromBytes("v2".getBytes(StandardCharsets.UTF_8));
        RecordVoid caseVoid = new RecordVoid(caseVoidId, VoidKind.CASE, CASE, T0 + 11, DHS, "Bystanders", true,
                3, Set.of(ALICE, BOB), 2, 1, 42_00L);
        RecordVoid handFiled = new RecordVoid(handFiledId, VoidKind.CHARGE, null, T0 + 13, DHS, "Wrong player",
                false, 1, Set.of(BOB), 5, 4, 7_00L);
        List<VoidChargeHolderRow> holders = List.of(
                new VoidChargeHolderRow(caseVoidId, ALICE),
                new VoidChargeHolderRow(handFiledId, BOB),
                new VoidChargeHolderRow(caseVoidId, BOB),
                new VoidChargeHolderRow(caseVoidId, ALICE));

        RecordVoidRow row = caseVoid.toRow();

        assertThat(row.voidKind()).isEqualTo("CASE");
        assertThat(RecordVoid.fromRow(row, holders)).isEqualTo(caseVoid);
        assertThat(RecordVoid.fromRow(handFiled.toRow(), holders)).isEqualTo(handFiled);
        assertThat(handFiled.withRecordsErased()).isEqualTo(new RecordVoid(handFiledId, VoidKind.CHARGE, null,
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
        RecordVoid handFiled = new RecordVoid(handFiledId, VoidKind.CHARGE, null, T0 + 13, DHS, "Wrong player",
                false, 1, Set.of(BOB), 5, 4, 7_00L);
        RecordVoid empty = new RecordVoid(emptyId, VoidKind.CASE, CASE, T0 + 17, DHS, "Nobody charged",
                true, 0, Set.of(), 0, 0, 0L);
        List<VoidChargeHolderRow> holders = List.of(
                new VoidChargeHolderRow(caseVoidId, ALICE),
                new VoidChargeHolderRow(handFiledId, BOB),
                new VoidChargeHolderRow(caseVoidId, BOB),
                new VoidChargeHolderRow(caseVoidId, ALICE));

        assertThat(RecordVoid.allFromRows(List.of(handFiled.toRow(), empty.toRow(), caseVoid.toRow()), holders))
                .containsExactly(handFiled, empty, caseVoid);
    }

    private static WantedLevelHistoryEntryDto charge(UUID criminal, long filedAt, int previous, int next,
            Integer minutes, long fineCents, String reason) {
        return new WantedLevelHistoryEntryDtoImp(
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
