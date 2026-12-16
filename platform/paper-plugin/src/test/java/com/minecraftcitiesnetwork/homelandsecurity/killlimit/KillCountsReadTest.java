package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import org.assertj.core.api.Assertions;


/**
 * What My Status reads off the kill limit: each victim's count and the total, decayed on their own
 * clocks at the moment of reading.
 */
class KillCountsReadTest {

    private static final long MINUTE = 60_000L;
    private static final long PAIR_DECAY = 60 * MINUTE;
    private static final long TOTAL_DECAY = 45 * MINUTE;

    private static final UUID VICTIM_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID VICTIM_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static KillLimitManager.Counter counter(int count, long checkpointAt) {
        return new KillLimitManager.Counter(UUID.randomUUID(), count, checkpointAt);
    }

    @Test
    @DisplayName("a player with no counters has no kills")
    void noCountersIsNoKills() {
        Assertions.assertThat(KillLimitManager.countsAt(Map.of(), PAIR_DECAY, Times.T0))
                .isEqualTo(new KillCounts(Map.of(), 0));
    }

    @Test
    @DisplayName("counts read as stored before a full period has passed")
    void readsCountsBeforeAnyDecay() {
        KillCounts counts = KillLimitManager.countsAt(
                Map.of(VICTIM_A, counter(3, Times.T0), VICTIM_B, counter(1, Times.T0)),
                counter(4, Times.T0),
                PAIR_DECAY, TOTAL_DECAY, Times.T0 + 30 * MINUTE);

        Assertions.assertThat(counts.perVictim()).isEqualTo(Map.of(VICTIM_A, 3, VICTIM_B, 1));
        Assertions.assertThat(counts.total()).isEqualTo(4);
    }

    @Test
    @DisplayName("each ledger loses one kill per full period on its own clock")
    void decaysEachLedgerOnItsOwnClock() {
        // 100 minutes on: one pair period (60) and two total periods (45).
        KillCounts counts = KillLimitManager.countsAt(
                Map.of(VICTIM_A, counter(3, Times.T0)),
                counter(5, Times.T0),
                PAIR_DECAY, TOTAL_DECAY, Times.T0 + 100 * MINUTE);

        Assertions.assertThat(counts.perVictim()).isEqualTo(Map.of(VICTIM_A, 2));
        Assertions.assertThat(counts.total()).isEqualTo(3);
    }

    @Test
    @DisplayName("a victim whose count has decayed to zero is left out, and nothing goes below zero")
    void dropsAVictimDecayedToZero() {
        KillCounts counts = KillLimitManager.countsAt(
                Map.of(VICTIM_A, counter(1, Times.T0), VICTIM_B, counter(2, Times.T0 + 250 * MINUTE)),
                counter(2, Times.T0),
                PAIR_DECAY, TOTAL_DECAY, Times.T0 + 300 * MINUTE);

        Assertions.assertThat(counts.perVictim()).isEqualTo(Map.of(VICTIM_B, 2));
        Assertions.assertThat(counts.total()).isZero();
    }

    @Test
    @DisplayName("reading does not change the counters")
    void readingChangesNothing() {
        KillLimitManager.Counter pair = counter(3, Times.T0);
        Map<UUID, KillLimitManager.Counter> byVictim = Map.of(VICTIM_A, pair);

        KillLimitManager.countsAt(byVictim, PAIR_DECAY, Times.T0 + 130 * MINUTE);

        Assertions.assertThat(KillLimitManager.countsAt(byVictim, PAIR_DECAY, Times.T0).perVictim())
                .isEqualTo(Map.of(VICTIM_A, 3));
    }
}
