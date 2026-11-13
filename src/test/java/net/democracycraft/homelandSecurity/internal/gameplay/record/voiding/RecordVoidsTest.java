package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The voids held in memory, which back the review list and the "already voided" check.
 */
class RecordVoidsTest {

    private static final long T0 = 1_712_345_678_000L;

    private static final UUID CASE = uuid("case");
    private static final UUID OTHER_CASE = uuid("other-case");
    private static final UUID DHS = uuid("dhs");

    @Test
    @DisplayName("the list reads newest first")
    void theListReadsEveryVoid() {
        RecordVoid older = recordVoid("older", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid newer = recordVoid("newer", VoidKind.CHARGE, OTHER_CASE, T0 + 9_000);
        RecordVoids voids = new RecordVoids();

        voids.put(older);
        voids.put(newer);

        assertThat(voids.all()).containsExactlyInAnyOrder(newer, older);
    }

    @Test
    @DisplayName("a removed void is no longer found")
    void aRemovedVoidIsGone() {
        RecordVoid kept = recordVoid("kept", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid removed = recordVoid("removed", VoidKind.CASE, OTHER_CASE, T0 + 2_000);
        RecordVoids voids = new RecordVoids();
        voids.put(kept);
        voids.put(removed);

        voids.remove(removed.voidUuid());

        assertThat(voids.find(removed.voidUuid())).isEmpty();
        assertThat(voids.find(kept.voidUuid())).contains(kept);
        assertThat(voids.isCaseVoided(OTHER_CASE)).isFalse();
    }

    @Test
    @DisplayName("a case void voids its case; a charge void leaves its case alone")
    void onlyACaseVoidVoidsItsCase() {
        RecordVoids voids = new RecordVoids();
        voids.put(recordVoid("case-void", VoidKind.CASE, CASE, T0 + 1_000));
        voids.put(recordVoid("charge-void", VoidKind.CHARGE, OTHER_CASE, T0 + 2_000));

        assertThat(voids.isCaseVoided(CASE)).isTrue();
        assertThat(voids.isCaseVoided(OTHER_CASE)).isFalse();
    }

    @Test
    @DisplayName("replacing every void drops the ones not given")
    void replaceAllDropsTheRest() {
        RecordVoid stale = recordVoid("stale", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid fresh = recordVoid("fresh", VoidKind.CHARGE, OTHER_CASE, T0 + 2_000);
        RecordVoids voids = new RecordVoids();
        voids.put(stale);

        voids.replaceAll(List.of(fresh));

        assertThat(voids.all()).containsExactlyInAnyOrder(fresh);
        assertThat(voids.isCaseVoided(CASE)).isFalse();
    }

    @Test
    @DisplayName("a case stays voided while another void of it is held")
    void aCaseStaysVoidedWhileAnotherVoidHoldsIt() {
        RecordVoid first = recordVoid("first", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid second = recordVoid("second", VoidKind.CASE, CASE, T0 + 2_000);
        RecordVoids voids = new RecordVoids();
        voids.put(first);
        voids.put(second);

        voids.remove(first.voidUuid());

        assertThat(voids.isCaseVoided(CASE)).isTrue();
    }

    @Test
    @DisplayName("replacing a case void with a charge void of the same id leaves its case live")
    void replacingAVoidUpdatesItsCase() {
        RecordVoid caseVoid = recordVoid("same", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid chargeVoid = recordVoid("same", VoidKind.CHARGE, CASE, T0 + 1_000);
        RecordVoids voids = new RecordVoids();
        voids.put(caseVoid);

        voids.put(chargeVoid);

        assertThat(voids.isCaseVoided(CASE)).isFalse();
        assertThat(voids.find(caseVoid.voidUuid())).contains(chargeVoid);
    }

    @Test
    @DisplayName("deleting a case forgets its case and charge voids, and no other case's")
    void removingACaseTakesItsVoids() {
        RecordVoid caseVoid = recordVoid("case-void", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid chargeVoid = recordVoid("charge-void", VoidKind.CHARGE, CASE, T0 + 2_000);
        RecordVoid otherVoid = recordVoid("other-void", VoidKind.CASE, OTHER_CASE, T0 + 3_000);
        RecordVoids voids = new RecordVoids();
        voids.put(caseVoid);
        voids.put(chargeVoid);
        voids.put(otherVoid);

        voids.removeCase(CASE);

        assertThat(voids.all()).containsExactlyInAnyOrder(otherVoid);
        assertThat(voids.isCaseVoided(CASE)).isFalse();
        assertThat(voids.isCaseVoided(OTHER_CASE)).isTrue();
    }

    @Test
    @DisplayName("a void still held is replaced; one reinstated meanwhile is not put back")
    void replaceIfPresentOnlyReplacesAHeldVoid() {
        RecordVoid held = recordVoid("held", VoidKind.CASE, CASE, T0 + 1_000);
        RecordVoid reinstated = recordVoid("reinstated", VoidKind.CASE, OTHER_CASE, T0 + 2_000);
        RecordVoids voids = new RecordVoids();
        voids.put(held);
        voids.put(reinstated);
        voids.remove(reinstated.voidUuid());

        assertThat(voids.replaceIfPresent(held.withRecordsErased())).isTrue();
        assertThat(voids.replaceIfPresent(reinstated.withRecordsErased())).isFalse();

        assertThat(voids.find(held.voidUuid())).contains(held.withRecordsErased());
        assertThat(voids.find(reinstated.voidUuid())).isEmpty();
        assertThat(voids.isCaseVoided(OTHER_CASE)).isFalse();
    }

    @Test
    @DisplayName("the voids to review are those nobody has upheld, oldest first")
    void toReviewIsUnreviewedOldestFirst() {
        RecordVoid newer = recordVoid("newer", VoidKind.CASE, CASE, T0 + 9_000);
        RecordVoid older = recordVoid("older", VoidKind.CHARGE, OTHER_CASE, T0 + 1_000);
        RecordVoid upheld = recordVoid("upheld", VoidKind.CHARGE, null, T0 + 500).withUpheld(T0 + 20_000, DHS);
        RecordVoids voids = new RecordVoids();
        voids.put(newer);
        voids.put(upheld);
        voids.put(older);

        assertThat(voids.all().stream().filter(VoidShowing.TO_REVIEW::shows).sorted(VoidShowing.OLDEST_FIRST))
                .containsExactly(older, newer);
        assertThat(voids.toReviewCount()).isEqualTo(2);
    }

    private static RecordVoid recordVoid(String name, VoidKind kind, UUID caseId, long at) {
        return new RecordVoid(uuid(name), kind, caseId, at, DHS, "Reason " + name, false, 1, Set.of(uuid("criminal")),
                2, 3, 4_00L);
    }

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
