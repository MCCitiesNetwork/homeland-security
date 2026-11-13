package net.democracycraft.homelandSecurity.internal.gameplay.duel;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A duel decides that a kill opens no case, so a duel that outlives its time, or one player ending
 * up in two at once, would let a killing go uninvestigated.
 */
class DuelRegistryTest {

    /** Far from both zero and now, so a clock defaulting to either shows. */
    private static final long NOW = 1_735_689_600_000L;
    private static final long MINUTE = 60_000L;

    private final DuelRegistry registry = new DuelRegistry();

    @Test
    void anAcceptedChallengeStartsADuelBetweenTheTwo() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);

        assertThat(registry.accept(BOB, ALICE, NOW + 1_000L, NOW + 5 * MINUTE))
                .contains(new Duel(ALICE, BOB, NOW + 5 * MINUTE));
        assertThat(registry.areDuelling(ALICE, BOB)).isTrue();
        assertThat(registry.areDuelling(BOB, ALICE)).isTrue();
        assertThat(registry.areDuelling(ALICE, CARL)).isFalse();
    }

    @Test
    void onlyThePlayerChallengedCanAccept() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);

        assertThat(registry.accept(ALICE, BOB, NOW, NOW + MINUTE)).isEmpty();
        assertThat(registry.areDuelling(ALICE, BOB)).isFalse();
    }

    @Test
    void aLapsedChallengeCannotBeAccepted() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);

        assertThat(registry.accept(BOB, ALICE, NOW + MINUTE, NOW + 2 * MINUTE)).isEmpty();
    }

    @Test
    void aDeclinedChallengeCannotBeAccepted() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);

        assertThat(registry.decline(BOB, ALICE)).isTrue();
        assertThat(registry.accept(BOB, ALICE, NOW, NOW + MINUTE)).isEmpty();
    }

    @Test
    @DisplayName("accepting one challenge withdraws every other challenge to or from either player")
    void acceptingWithdrawsTheOtherChallenges() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        registry.challenge(CARL, BOB, NOW + MINUTE);
        registry.challenge(ALICE, DANA, NOW + MINUTE);

        registry.accept(BOB, ALICE, NOW, NOW + MINUTE);

        assertThat(registry.hasChallenge(CARL, BOB, NOW)).isFalse();
        assertThat(registry.hasChallenge(ALICE, DANA, NOW)).isFalse();
    }

    @Test
    void nobodyIsInTwoDuels() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        registry.accept(BOB, ALICE, NOW, NOW + 5 * MINUTE);
        registry.challenge(CARL, ALICE, NOW + MINUTE);

        assertThat(registry.accept(ALICE, CARL, NOW, NOW + 5 * MINUTE)).isEmpty();
        assertThat(registry.areDuelling(ALICE, CARL)).isFalse();
    }

    @Test
    void aDuelThatRunsOutEndsOnceAndFreesBothPlayers() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        Duel duel = registry.accept(BOB, ALICE, NOW, NOW + 5 * MINUTE).orElseThrow();

        assertThat(registry.expire(NOW + 5 * MINUTE - 1)).isEmpty();
        assertThat(registry.expire(NOW + 5 * MINUTE)).containsExactly(duel);
        assertThat(registry.expire(NOW + 6 * MINUTE)).isEmpty();
        assertThat(registry.duelOf(ALICE)).isEmpty();
        assertThat(registry.duelOf(BOB)).isEmpty();
    }

    @Test
    void theWarningComesOnceAndOnlyInsideItsWindow() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        Duel duel = registry.accept(BOB, ALICE, NOW, NOW + MINUTE).orElseThrow();

        assertThat(registry.dueForWarning(NOW, 10_000L)).isEmpty();
        assertThat(registry.dueForWarning(NOW + 50_000L, 10_000L)).containsExactly(duel);
        assertThat(registry.dueForWarning(NOW + 55_000L, 10_000L)).isEmpty();
    }

    @Test
    void aZeroWarningWarnsNobody() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        registry.accept(BOB, ALICE, NOW, NOW + MINUTE);

        assertThat(registry.dueForWarning(NOW + MINUTE - 1, 0L)).isEmpty();
    }

    @Test
    void aPlayerWhoLeavesEndsTheirDuel() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        Duel duel = registry.accept(BOB, ALICE, NOW, NOW + MINUTE).orElseThrow();

        assertThat(registry.forget(ALICE)).contains(duel);
        assertThat(registry.duelOf(BOB)).isEmpty();
    }

    @Test
    void aPlayerWhoLeavesWithdrawsTheirChallengesBothWays() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        registry.challenge(CARL, ALICE, NOW + MINUTE);

        registry.forget(ALICE);

        assertThat(registry.hasChallenge(ALICE, BOB, NOW)).isFalse();
        assertThat(registry.hasChallenge(CARL, ALICE, NOW)).isFalse();
    }

    @Test
    void nobodyDuelsThemselves() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);
        registry.accept(BOB, ALICE, NOW, NOW + MINUTE);

        assertThat(registry.areDuelling(ALICE, ALICE)).isFalse();
    }

    @Test
    void aChallengeSaysWhenItLapsesUntilItHas() {
        registry.challenge(ALICE, BOB, NOW + MINUTE);

        assertThat(registry.challengeExpiresAtMs(ALICE, BOB, NOW)).hasValue(NOW + MINUTE);
        assertThat(registry.challengeExpiresAtMs(BOB, ALICE, NOW)).isEmpty();
        assertThat(registry.challengeExpiresAtMs(ALICE, BOB, NOW + MINUTE)).isEmpty();
    }
}
