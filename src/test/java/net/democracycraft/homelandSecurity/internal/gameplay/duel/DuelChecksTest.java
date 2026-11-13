package net.democracycraft.homelandSecurity.internal.gameplay.duel;

import static org.assertj.core.api.Assertions.assertThat;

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
        assertThat(DuelChecks.challenge(false, FREE, FREE)).isEmpty();
        assertThat(DuelChecks.accept(true, FREE, FREE)).isEmpty();
    }

    @Test
    void nobodyMayChallengeThemselves() {
        assertThat(DuelChecks.challenge(true, FREE, FREE)).contains(DuelRefusal.SELF);
    }

    @Test
    void aFightOnEitherSideRefusesTheDuel() {
        assertThat(DuelChecks.challenge(false, FIGHTING, FREE)).contains(DuelRefusal.IN_COMBAT);
        assertThat(DuelChecks.challenge(false, FREE, FIGHTING)).contains(DuelRefusal.OTHER_IN_COMBAT);
        assertThat(DuelChecks.accept(true, FIGHTING, FREE)).contains(DuelRefusal.IN_COMBAT);
        assertThat(DuelChecks.accept(true, FREE, FIGHTING)).contains(DuelRefusal.OTHER_IN_COMBAT);
    }

    @Test
    void aDuelOnEitherSideRefusesAnother() {
        assertThat(DuelChecks.challenge(false, DUELLING, FREE)).contains(DuelRefusal.ALREADY_DUELLING);
        assertThat(DuelChecks.challenge(false, FREE, DUELLING)).contains(DuelRefusal.OTHER_DUELLING);
        assertThat(DuelChecks.accept(true, DUELLING, FREE)).contains(DuelRefusal.ALREADY_DUELLING);
        assertThat(DuelChecks.accept(true, FREE, DUELLING)).contains(DuelRefusal.OTHER_DUELLING);
    }

    @Test
    void thePlayerAskingIsToldAboutThemselvesFirst() {
        assertThat(DuelChecks.challenge(false, BOTH, BOTH)).contains(DuelRefusal.ALREADY_DUELLING);
        assertThat(DuelChecks.challenge(false, FIGHTING, DUELLING)).contains(DuelRefusal.IN_COMBAT);
    }

    @Test
    void acceptingWithNoOpenChallengeSaysSoBeforeAnythingElse() {
        assertThat(DuelChecks.accept(false, BOTH, BOTH)).contains(DuelRefusal.NO_CHALLENGE);
    }

    @Test
    void aRefusalNamesThePlayerItIsAbout() {
        assertThat(DuelRefusal.IN_COMBAT.aboutOther()).isFalse();
        assertThat(DuelRefusal.ALREADY_DUELLING.aboutOther()).isFalse();
        assertThat(DuelRefusal.OTHER_IN_COMBAT.aboutOther()).isTrue();
        assertThat(DuelRefusal.OTHER_DUELLING.aboutOther()).isTrue();
        assertThat(DuelRefusal.NO_CHALLENGE.aboutOther()).isTrue();
    }
}
