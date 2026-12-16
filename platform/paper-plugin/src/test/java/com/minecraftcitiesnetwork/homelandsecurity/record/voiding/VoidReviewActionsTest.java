package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.assertj.core.api.Assertions;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Which buttons the void review screen shows, for a void and the viewer's nodes.
 */
class VoidReviewActionsTest {

    private static final long T0 = 1_712_345_678_000L;

    private static final UUID CASE = uuid("case");
    private static final UUID DHS = uuid("dhs");

    @Test
    @DisplayName("a cleared case void offers open, reinstate and, to an admin, delete")
    void aClearedCaseVoidOffersEverythingButClear() {
        RecordVoid cleared = recordVoid(VoidKind.CASE, CASE, true);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(cleared), true, true))
                .isEqualTo(new VoidReviewActions(true, true, false, true, true));
    }

    @Test
    @DisplayName("a reviewer without admin tools cannot delete")
    void deleteNeedsAdminTools() {
        RecordVoid cleared = recordVoid(VoidKind.CASE, CASE, true);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(cleared), true, false))
                .isEqualTo(new VoidReviewActions(true, true, false, false, true));
    }

    @Test
    @DisplayName("a void whose records are not cleared offers clear records, and no reinstate or delete")
    void notClearedOffersOnlyClear() {
        RecordVoid notCleared = recordVoid(VoidKind.CASE, CASE, false);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(notCleared), true, true))
                .isEqualTo(new VoidReviewActions(true, false, true, false, false));
    }

    @Test
    @DisplayName("a charge void can be reinstated but has no case to delete")
    void aChargeVoidHasNoDelete() {
        RecordVoid charge = recordVoid(VoidKind.CHARGE, CASE, true);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(charge), true, true))
                .isEqualTo(new VoidReviewActions(true, true, false, false, true));
    }

    @Test
    @DisplayName("a charge filed by hand has no case to open")
    void aChargeFiledByHandHasNoCase() {
        RecordVoid byHand = recordVoid(VoidKind.CHARGE, null, true);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(byHand), true, true).openCase()).isFalse();
    }

    @Test
    @DisplayName("a void already upheld is not offered Mark Upheld again")
    void anUpheldVoidIsNotUpheldAgain() {
        RecordVoid upheld = recordVoid(VoidKind.CASE, CASE, true).withUpheld(T0 + 50_000L, DHS);

        Assertions.assertThat(VoidReviewActions.of(Optional.of(upheld), true, true).uphold()).isFalse();
    }

    @Test
    @DisplayName("a void that is gone, or a viewer who may not review, gets nothing")
    void goneOrNotAReviewerGetsNothing() {
        RecordVoid cleared = recordVoid(VoidKind.CASE, CASE, true);

        Assertions.assertThat(VoidReviewActions.of(Optional.empty(), true, true)).isEqualTo(VoidReviewActions.NONE);
        Assertions.assertThat(VoidReviewActions.of(Optional.of(cleared), false, true)).isEqualTo(VoidReviewActions.NONE);
    }

    private static RecordVoid recordVoid(VoidKind kind, @Nullable UUID caseId, boolean recordsErased) {
        UUID voidUuid = uuid("void-" + kind + "-" + caseId + "-" + recordsErased);
        return caseId == null
                ? new RecordVoid(voidUuid, kind, T0 + 41_000L, DHS, "Bystander named by the old blame rule", recordsErased, 2,
                        Set.of(uuid("criminal")), 1, 1, 1_234_56L)
                : new RecordVoid(voidUuid, kind, caseId, T0 + 41_000L, DHS, "Bystander named by the old blame rule",
                        recordsErased, 2, Set.of(uuid("criminal")), 1, 1, 1_234_56L);
    }

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
