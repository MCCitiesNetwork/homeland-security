package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;

/** The hand-off between a weapon plugin's event and the one damage event that records the hit. */
class PendingWeaponHitsTest {

    private static WeaponHit hit(long tick) {
        return new WeaponHit(ALICE, BOB, new byte[] {1, 2, 3}, true,
                LocationDto.of(OVERWORLD, 10.5D, 65.0D, -3.25D), 27.5D, 91.0F, -4.5F, tick);
    }

    @Test
    void aHitIsConsumedOnceOnTheTickItWasStored() {
        PendingWeaponHits hits = new PendingWeaponHits();
        hits.store(hit(400L));

        assertThat(hits.consume(ALICE, BOB, 400L)).map(WeaponHit::distance).contains(27.5D);
        assertThat(hits.consume(ALICE, BOB, 400L)).as("consumed means gone").isEmpty();
        assertThat(hits.size()).isZero();
    }

    @Test
    @DisplayName("a hit whose damage event never came is stale, and does not attach to the next punch")
    void aStaleHitIsDiscarded() {
        PendingWeaponHits hits = new PendingWeaponHits();
        hits.store(hit(400L));

        assertThat(hits.consume(ALICE, BOB, 401L)).isEmpty();
        assertThat(hits.size()).as("discarded, not left to wait").isZero();
    }

    @Test
    void theOtherWayRoundIsADifferentPair() {
        PendingWeaponHits hits = new PendingWeaponHits();
        hits.store(hit(400L));

        assertThat(hits.consume(BOB, ALICE, 400L)).isEmpty();
        assertThat(hits.size()).isEqualTo(1);
    }
}
