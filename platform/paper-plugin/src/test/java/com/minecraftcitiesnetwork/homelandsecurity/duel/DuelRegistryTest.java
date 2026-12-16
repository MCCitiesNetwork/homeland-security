package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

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
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);

        Assertions.assertThat(registry.accept(Players.BOB, Players.ALICE, NOW + 1_000L, NOW + 5 * MINUTE))
                .contains(new Duel(Players.ALICE, Players.BOB, NOW + 5 * MINUTE));
        Assertions.assertThat(registry.areDuelling(Players.ALICE, Players.BOB)).isTrue();
        Assertions.assertThat(registry.areDuelling(Players.BOB, Players.ALICE)).isTrue();
        Assertions.assertThat(registry.areDuelling(Players.ALICE, Players.CARL)).isFalse();
    }

    @Test
    void onlyThePlayerChallengedCanAccept() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);

        Assertions.assertThat(registry.accept(Players.ALICE, Players.BOB, NOW, NOW + MINUTE)).isEmpty();
        Assertions.assertThat(registry.areDuelling(Players.ALICE, Players.BOB)).isFalse();
    }

    @Test
    void aLapsedChallengeCannotBeAccepted() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);

        Assertions.assertThat(registry.accept(Players.BOB, Players.ALICE, NOW + MINUTE, NOW + 2 * MINUTE)).isEmpty();
    }

    @Test
    void aDeclinedChallengeCannotBeAccepted() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);

        Assertions.assertThat(registry.decline(Players.BOB, Players.ALICE)).isTrue();
        Assertions.assertThat(registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE)).isEmpty();
    }

    @Test
    @DisplayName("accepting one challenge withdraws every other challenge to or from either player")
    void acceptingWithdrawsTheOtherChallenges() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        registry.challenge(Players.CARL, Players.BOB, NOW + MINUTE);
        registry.challenge(Players.ALICE, Players.DANA, NOW + MINUTE);

        registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE);

        Assertions.assertThat(registry.hasChallenge(Players.CARL, Players.BOB, NOW)).isFalse();
        Assertions.assertThat(registry.hasChallenge(Players.ALICE, Players.DANA, NOW)).isFalse();
    }

    @Test
    void nobodyIsInTwoDuels() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        registry.accept(Players.BOB, Players.ALICE, NOW, NOW + 5 * MINUTE);
        registry.challenge(Players.CARL, Players.ALICE, NOW + MINUTE);

        Assertions.assertThat(registry.accept(Players.ALICE, Players.CARL, NOW, NOW + 5 * MINUTE)).isEmpty();
        Assertions.assertThat(registry.areDuelling(Players.ALICE, Players.CARL)).isFalse();
    }

    @Test
    void aDuelThatRunsOutEndsOnceAndFreesBothPlayers() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        Duel duel = registry.accept(Players.BOB, Players.ALICE, NOW, NOW + 5 * MINUTE).orElseThrow();

        Assertions.assertThat(registry.expire(NOW + 5 * MINUTE - 1)).isEmpty();
        Assertions.assertThat(registry.expire(NOW + 5 * MINUTE)).containsExactly(duel);
        Assertions.assertThat(registry.expire(NOW + 6 * MINUTE)).isEmpty();
        Assertions.assertThat(registry.duelOf(Players.ALICE)).isEmpty();
        Assertions.assertThat(registry.duelOf(Players.BOB)).isEmpty();
    }

    @Test
    void theWarningComesOnceAndOnlyInsideItsWindow() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        Duel duel = registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE).orElseThrow();

        Assertions.assertThat(registry.dueForWarning(NOW, 10_000L)).isEmpty();
        Assertions.assertThat(registry.dueForWarning(NOW + 50_000L, 10_000L)).containsExactly(duel);
        Assertions.assertThat(registry.dueForWarning(NOW + 55_000L, 10_000L)).isEmpty();
    }

    @Test
    void aZeroWarningWarnsNobody() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE);

        Assertions.assertThat(registry.dueForWarning(NOW + MINUTE - 1, 0L)).isEmpty();
    }

    @Test
    void aPlayerWhoLeavesEndsTheirDuel() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        Duel duel = registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE).orElseThrow();

        Assertions.assertThat(registry.forget(Players.ALICE)).contains(duel);
        Assertions.assertThat(registry.duelOf(Players.BOB)).isEmpty();
    }

    @Test
    void aPlayerWhoLeavesWithdrawsTheirChallengesBothWays() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        registry.challenge(Players.CARL, Players.ALICE, NOW + MINUTE);

        registry.forget(Players.ALICE);

        Assertions.assertThat(registry.hasChallenge(Players.ALICE, Players.BOB, NOW)).isFalse();
        Assertions.assertThat(registry.hasChallenge(Players.CARL, Players.ALICE, NOW)).isFalse();
    }

    @Test
    void nobodyDuelsThemselves() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);
        registry.accept(Players.BOB, Players.ALICE, NOW, NOW + MINUTE);

        Assertions.assertThat(registry.areDuelling(Players.ALICE, Players.ALICE)).isFalse();
    }

    @Test
    void aChallengeSaysWhenItLapsesUntilItHas() {
        registry.challenge(Players.ALICE, Players.BOB, NOW + MINUTE);

        Assertions.assertThat(registry.challengeExpiresAtMs(Players.ALICE, Players.BOB, NOW)).hasValue(NOW + MINUTE);
        Assertions.assertThat(registry.challengeExpiresAtMs(Players.BOB, Players.ALICE, NOW)).isEmpty();
        Assertions.assertThat(registry.challengeExpiresAtMs(Players.ALICE, Players.BOB, NOW + MINUTE)).isEmpty();
    }
}
