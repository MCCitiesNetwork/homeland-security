package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidChargeEntity;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

/** A stored point's rule: the three columns that were always kept, and the grace V14 added. */
class WantedLevelHistoryEntityTest {

    private static final UUID ID = UUID.nameUUIDFromBytes(new byte[] {1});

    @Test
    @DisplayName("a point stored before V14 has no grace column, and reads as a judgement that kept no grace")
    void aPointWithNoGraceColumnReadsAsNoGrace() {
        WantedLevelHistoryEntity history = new WantedLevelHistoryEntity(ID, ID, 1_700_000_000_123L, 1, 2, null, null, null, null,
                null, null, null, 31_000L, 0.75D, true, null, null);
        RecordVoidChargeEntity charge = new RecordVoidChargeEntity(ID, ID, ID, null, 1_700_000_000_123L, 1, null, null, null,
                31_000L, 0.75D, true, null, null);

        Assertions.assertThat(history.judgement()).contains(new ChargeJudgement(31_000L, 0.75D, true));
        Assertions.assertThat(charge.judgement()).contains(new ChargeJudgement(31_000L, 0.75D, true));
    }

    @Test
    @DisplayName("a point with all four columns is judged by the grace it holds, and one missing a rule column by none")
    void aPointKeepsItsGrace() {
        WantedLevelHistoryEntity whole = new WantedLevelHistoryEntity(ID, ID, 1_700_000_000_123L, 1, 2, null, null, null, null,
                null, null, null, 31_000L, 0.75D, true, 7_000L, null);
        WantedLevelHistoryEntity partial = new WantedLevelHistoryEntity(ID, ID, 1_700_000_000_123L, 1, 2, null, null, null, null,
                null, null, null, 31_000L, null, true, 7_000L, null);

        Assertions.assertThat(whole.judgement()).contains(new ChargeJudgement(31_000L, 0.75D, true, 7_000L));
        Assertions.assertThat(partial.judgement()).isEmpty();
    }
}
