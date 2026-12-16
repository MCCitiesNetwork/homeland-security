package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.Test;

/**
 * A duel decides that a kill opens no case, so one started while either player was already in a
 * fight would erase the case for a fight already underway.
 */
class DuelChecksTest {

    private static final DuelChecks.Standing FREE = new DuelChecks.Standing(false, false);
    private static final DuelChecks.Standing DUELLING = new DuelChecks.Standing(true, false);
    private static final DuelChecks.Standing FIGHTING = new DuelChecks.Standing(false, true);
    private static final DuelChecks.Standing BOTH = new DuelChecks.Standing(true, true);

    @Test
    void twoFreePlayersMayDuel() {
        Assertions.assertThat(DuelChecks.challenge(false, FREE, FREE)).isEmpty();
        Assertions.assertThat(DuelChecks.accept(true, FREE, FREE)).isEmpty();
    }

    @Test
    void nobodyMayChallengeThemselves() {
        Assertions.assertThat(DuelChecks.challenge(true, FREE, FREE)).contains(DuelRefusal.SELF);
    }

    @Test
    void aFightOnEitherSideRefusesTheDuel() {
        Assertions.assertThat(DuelChecks.challenge(false, FIGHTING, FREE)).contains(DuelRefusal.IN_COMBAT);
        Assertions.assertThat(DuelChecks.challenge(false, FREE, FIGHTING)).contains(DuelRefusal.OTHER_IN_COMBAT);
        Assertions.assertThat(DuelChecks.accept(true, FIGHTING, FREE)).contains(DuelRefusal.IN_COMBAT);
        Assertions.assertThat(DuelChecks.accept(true, FREE, FIGHTING)).contains(DuelRefusal.OTHER_IN_COMBAT);
    }

    @Test
    void aDuelOnEitherSideRefusesAnother() {
        Assertions.assertThat(DuelChecks.challenge(false, DUELLING, FREE)).contains(DuelRefusal.ALREADY_DUELLING);
        Assertions.assertThat(DuelChecks.challenge(false, FREE, DUELLING)).contains(DuelRefusal.OTHER_DUELLING);
        Assertions.assertThat(DuelChecks.accept(true, DUELLING, FREE)).contains(DuelRefusal.ALREADY_DUELLING);
        Assertions.assertThat(DuelChecks.accept(true, FREE, DUELLING)).contains(DuelRefusal.OTHER_DUELLING);
    }

    @Test
    void thePlayerAskingIsToldAboutThemselvesFirst() {
        Assertions.assertThat(DuelChecks.challenge(false, BOTH, BOTH)).contains(DuelRefusal.ALREADY_DUELLING);
        Assertions.assertThat(DuelChecks.challenge(false, FIGHTING, DUELLING)).contains(DuelRefusal.IN_COMBAT);
    }

    @Test
    void acceptingWithNoOpenChallengeSaysSoBeforeAnythingElse() {
        Assertions.assertThat(DuelChecks.accept(false, BOTH, BOTH)).contains(DuelRefusal.NO_CHALLENGE);
    }

    @Test
    void aRefusalNamesThePlayerItIsAbout() {
        Assertions.assertThat(DuelRefusal.IN_COMBAT.aboutOther()).isFalse();
        Assertions.assertThat(DuelRefusal.ALREADY_DUELLING.aboutOther()).isFalse();
        Assertions.assertThat(DuelRefusal.OTHER_IN_COMBAT.aboutOther()).isTrue();
        Assertions.assertThat(DuelRefusal.OTHER_DUELLING.aboutOther()).isTrue();
        Assertions.assertThat(DuelRefusal.NO_CHALLENGE.aboutOther()).isTrue();
    }
}
