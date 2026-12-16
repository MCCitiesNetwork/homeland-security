package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Which life each player is in, and which life harm that lands now was begun in. */
class PlayerLivesTest {

    private final PlayerLives lives = new PlayerLives();

    @Test
    @DisplayName("a death after the harm was begun and no later than it lands is counted")
    void aDeathBetweenIsCounted() {
        lives.died(Players.ALICE, 1_000L);

        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 990L, 1_010L)).isEqualTo(1);
        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 990L, 1_000L)).as("landing on the tick they died").isEqualTo(1);
    }

    @Test
    @DisplayName("every death between is counted, for harm that outlives two of them")
    void everyDeathBetweenIsCounted() {
        lives.died(Players.ALICE, 1_000L);
        lives.died(Players.ALICE, 1_400L);
        lives.died(Players.ALICE, 1_900L);

        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 900L, 1_500L)).isEqualTo(2);
        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 900L, 2_000L)).isEqualTo(3);
        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 1_200L, 1_500L)).isEqualTo(1);
    }

    @Test
    @DisplayName("harm begun after the death, or landing before it, counts none; begun on its very tick, it came before the death")
    void otherwiseNone() {
        lives.died(Players.ALICE, 1_000L);

        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 1_005L, 1_010L)).isZero();
        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 980L, 990L)).isZero();
        Assertions.assertThat(lives.deathsBetween(Players.ALICE, 1_000L, 1_010L))
                .as("a dead player begins nothing, and nobody comes back on the tick they died").isEqualTo(1);
        Assertions.assertThat(lives.deathsBetween(Players.BOB, 990L, 1_010L)).as("somebody who never died").isZero();
    }

    @Test
    @DisplayName("deaths older than the horizon are let go of as others are noted; which life somebody is in is never let go")
    void oldDeathsAreLetGo() {
        long[] wall = {0L};
        PlayerLives onTheClock = new PlayerLives(() -> wall[0]);
        onTheClock.died(Players.ALICE, 0L);
        onTheClock.died(Players.ALICE, 10L);
        wall[0] = PlayerLives.HORIZON.toMillis() + 1L;
        onTheClock.died(Players.BOB, 20L);

        Assertions.assertThat(onTheClock.kept()).isEqualTo(1);
        Assertions.assertThat(onTheClock.life(Players.ALICE)).isEqualTo(2);
    }

    @Test
    @DisplayName("past the horizon nothing is written as of a life a death ended: not harm begun before it, not a pet's bite")
    void pastTheHorizonNothingIsOfTheEndedLife() {
        long[] wall = {0L};
        PlayerLives onTheClock = new PlayerLives(() -> wall[0]);
        onTheClock.died(Players.ALICE, 1_000L);

        Assertions.assertThat(onTheClock.lifeBegun(Players.ALICE, 900L, 2_000L)).as("within the horizon").isZero();
        Assertions.assertThat(onTheClock.lifeWhileDead(Players.ALICE)).as("within the horizon").isZero();
        wall[0] = PlayerLives.HORIZON.toMillis() + 1L;
        Assertions.assertThat(onTheClock.lifeBegun(Players.ALICE, 900L, 90_000L)).isEqualTo(1);
        Assertions.assertThat(onTheClock.lifeWhileDead(Players.ALICE)).isEqualTo(1);
    }

    @Test
    @DisplayName("a life is how many times they have died: 0 before the first death, one more after each")
    void aLifeIsHowOftenTheyDied() {
        Assertions.assertThat(lives.life(Players.ALICE)).isZero();
        Assertions.assertThat(lives.lifeWhileDead(Players.ALICE)).as("nobody's life has ended yet").isZero();
        lives.died(Players.ALICE, 1_000L);
        lives.died(Players.ALICE, 2_000L);

        Assertions.assertThat(lives.life(Players.ALICE)).isEqualTo(2);
        Assertions.assertThat(lives.lifeWhileDead(Players.ALICE)).isEqualTo(1);
        Assertions.assertThat(lives.life(Players.BOB)).isZero();
    }

    @Test
    @DisplayName("harm is of the life it was begun in: the life now, less each death after it was begun")
    void harmIsOfTheLifeItWasBegunIn() {
        lives.died(Players.ALICE, 1_000L);
        lives.died(Players.ALICE, 1_400L);

        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 900L, 1_500L)).as("begun before both").isZero();
        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 1_200L, 1_500L)).as("begun between").isEqualTo(1);
        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 1_450L, 1_500L)).as("begun after both").isEqualTo(2);
        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 1_400L, 1_500L)).as("begun on a death's tick: of the life it ended")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("somebody who died on the tick a hit lands is dead as it lands: the hit is of the life that just ended")
    void deadOnTheTickItLands() {
        lives.died(Players.ALICE, 1_000L);

        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 1_000L, 1_000L)).as("begun and landing on the tick she died").isZero();
        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 1_000L)).isZero();
        Assertions.assertThat(lives.lifeBegun(Players.ALICE, 1_001L, 1_001L)).as("the next tick").isEqualTo(1);
        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 1_001L)).isEqualTo(1);
    }

    @Test
    @DisplayName("a hit that landed on an earlier tick, read after a death since, landed on the life they were in then")
    void aHitReadAfterADeathLandedOnTheLifeBefore() {
        lives.died(Players.ALICE, 1_000L);
        lives.died(Players.ALICE, 1_010L);

        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 1_005L)).as("between the two").isEqualTo(1);
        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 990L)).as("before both").isZero();
        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 1_000L)).as("on the first: the life it ended").isZero();
        Assertions.assertThat(lives.lifeStruck(Players.ALICE, 1_011L)).as("after both").isEqualTo(2);
    }
}
