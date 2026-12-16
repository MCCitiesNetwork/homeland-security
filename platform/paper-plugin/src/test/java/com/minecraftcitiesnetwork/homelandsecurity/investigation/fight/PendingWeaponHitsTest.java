package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/** The hand-off between a weapon plugin's event and the one damage event that records the hit. */
class PendingWeaponHitsTest {

    private static WeaponHit hit(long tick) {
        return new WeaponHit(Players.ALICE, Players.BOB, new byte[] {1, 2, 3}, true,
                LocationDto.of(Players.OVERWORLD, 10.5D, 65.0D, -3.25D), 27.5D, 91.0F, -4.5F, tick);
    }

    @Test
    void aHitIsConsumedOnceOnTheTickItWasStored() {
        PendingWeaponHits hits = new PendingWeaponHits(() -> true);
        hits.store(hit(400L));

        Assertions.assertThat(hits.consume(Players.ALICE, Players.BOB, 400L)).map(WeaponHit::distance).contains(27.5D);
        Assertions.assertThat(hits.consume(Players.ALICE, Players.BOB, 400L)).as("consumed means gone").isEmpty();
        Assertions.assertThat(hits.size()).isZero();
    }

    @Test
    @DisplayName("a hit whose damage event never came is stale, and does not attach to the next punch")
    void aStaleHitIsDiscarded() {
        PendingWeaponHits hits = new PendingWeaponHits(() -> true);
        hits.store(hit(400L));

        Assertions.assertThat(hits.consume(Players.ALICE, Players.BOB, 401L)).isEmpty();
        Assertions.assertThat(hits.size()).as("discarded, not left to wait").isZero();
    }

    @Test
    void theOtherWayRoundIsADifferentPair() {
        PendingWeaponHits hits = new PendingWeaponHits(() -> true);
        hits.store(hit(400L));

        Assertions.assertThat(hits.consume(Players.BOB, Players.ALICE, 400L)).isEmpty();
        Assertions.assertThat(hits.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("a call from any other thread than the main one is refused, not paired by a tick that means nothing there")
    void offTheMainThreadIsRefused() {
        PendingWeaponHits hits = new PendingWeaponHits(() -> false);

        Assertions.assertThatThrownBy(() -> hits.store(hit(400L))).isInstanceOf(IllegalStateException.class);
        Assertions.assertThatThrownBy(() -> hits.consume(Players.ALICE, Players.BOB, 400L))
                .isInstanceOf(IllegalStateException.class);
    }
}
