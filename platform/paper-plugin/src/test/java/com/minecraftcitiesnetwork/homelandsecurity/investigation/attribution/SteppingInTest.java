package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

/**
 * Stepping in for somebody: the grace after the person defended is killed, an attacker who kills
 * whoever stepped in against them, and the window a told bystander is shown.
 * <p>
 * Each fixture hit lands a second after the one before, and {@code pause} adds whole seconds.
 */
class SteppingInTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;
    private static final AttributionRule NO_GRACE = new AttributionRule(30_000L, 0.8D, true, 0L);
    private static final UUID WOLF = Players.named("bob's-wolf");
    private static final AttributionRule NOBODY_ELSE = new AttributionRule(30_000L, 0.8D, false, 10_000L);

    @Test
    @DisplayName("Alice was told, Bob killed Carl, and Alice struck Bob nine seconds later: she was defending Carl")
    void aStepInInsideTheGraceIsDefence() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .kill(Players.BOB, Players.CARL)
                .pause(8)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, NO_GRACE)).isFalse();
    }

    @Test
    @DisplayName("Alice's first blow is inside the grace and her burn kills Bob after it: she was defending Carl")
    void aBurnBegunInsideTheGraceIsDefence() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .kill(Players.BOB, Players.CARL)
                .pause(8)
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("the grace is only after a killing by the attacker: Carl killed by Dana leaves Alice defending nobody from Bob")
    void theGraceIsOnlyAfterTheAttackersKilling() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .kill(Players.DANA, Players.CARL)
                .pause(3)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("the grace is only after a killing by the attacker: Carl killed by a zombie leaves Alice defending nobody")
    void aCreaturesKillingStartsNoGrace() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .mobKill(Players.CARL, "ZOMBIE")
                .pause(3)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("Bob attacks Carl, told Alice steps in, Bob kills Alice: Bob was not defending himself")
    void theAttackerWhoKillsWhoeverSteppedInIsNotDefending() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("the same, in a fight stored before lives were kept")
    void theAttackerWhoKillsWhoeverSteppedInIsNotDefendingAsBeforeLives() {
        FightDto fight = Fights.fight()
                .livesNotRecorded()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("Alice was never told: her first blow opened on Bob, and Bob killing her was defending himself")
    void anUntoldStepInIsAnOpeningBlow() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("on a server where stepping in is no defence, a step-in is an opening blow, and Bob killing Alice was defence")
    void withNoDefendingOthersAStepInIsAnOpeningBlow() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, NOBODY_ELSE)).isTrue();
    }

    @Test
    @DisplayName("Carl stepped in for Bob's victim, so Bob's step-in was against the one defending: Carl killing Bob is defence")
    void aChainOfStepInsIsFollowedBack() {
        // Bob attacks Dana; Carl, told, steps in on Bob. Alice was told only of Bob's attack: her blow on
        // Carl defends nobody, and Carl killing her is Carl defending himself.
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .told(Players.BOB, Players.DANA, Players.CARL)
                .melee(Players.CARL, Players.BOB)
                .told(Players.CARL, Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.CARL)
                .kill(Players.CARL, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.CARL, RULE)).isTrue();
    }

    @Test
    @DisplayName("whoever steps in is told so, and the attacker is promised nothing")
    void theOpeningOfAStepInIsKnown() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.defendedByOpening(fight, RULE)).contains(Players.CARL);
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(fight, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(fight, Players.ALICE, Players.BOB, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("an opening blow by somebody never told defends nobody, and its target may defend themselves")
    void anOrdinaryOpeningDefendsNobody() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.defendedByOpening(fight, RULE)).isEmpty();
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(fight, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("Bob's wolf attacks Carl, and told Alice strikes the wolf: she stepped in, and may still while the wolf goes on")
    void steppingInAgainstAWolf() {
        Fights building = Fights.fight()
                .petBite(WOLF, Players.BOB, Players.CARL, 2.0D)
                .told(WOLF, Players.CARL, Players.ALICE);
        long bite = building.nextTimestampMs() - 1_000L;
        FightDto bitten = building.build();
        StepInNotice notice = bitten.stepInNotices().iterator().next();

        Assertions.assertThat(SelfDefenceResolver.stepInWindow(bitten, notice, 0, bite + 3_000L, RULE)).isPresent();

        FightDto struck = Fights.fight()
                .petBite(WOLF, Players.BOB, Players.CARL, 2.0D)
                .told(WOLF, Players.CARL, Players.ALICE)
                .hitOnPet(Players.ALICE, WOLF, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.defendedByOpening(struck, RULE)).contains(Players.CARL);
    }

    @Test
    @DisplayName("a told bystander's window runs to a window after the attacker's last blow, then to the grace after the killing")
    void theWindowFollowsTheAttack() {
        Fights building = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE);
        long lastBlow = building.nextTimestampMs();
        FightDto attacked = building.melee(Players.BOB, Players.CARL).build();
        StepInNotice notice = attacked.stepInNotices().iterator().next();

        Optional<StepInWindow> open = SelfDefenceResolver.stepInWindow(attacked, notice, 0, lastBlow + 5_000L, RULE);
        Assertions.assertThat(open).map(StepInWindow::untilMs).contains(lastBlow + RULE.windowMs());
        Assertions.assertThat(open).map(StepInWindow::defendedDied).contains(false);
        Assertions.assertThat(SelfDefenceResolver.stepInWindow(attacked, notice, 0, lastBlow + RULE.windowMs() + 2_000L, RULE)).isEmpty();

        Fights killing = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE);
        long death = killing.nextTimestampMs();
        FightDto killed = killing.kill(Players.BOB, Players.CARL).build();
        StepInNotice told = killed.stepInNotices().iterator().next();

        Optional<StepInWindow> grace = SelfDefenceResolver.stepInWindow(killed, told, 0, death + 4_000L, RULE);
        Assertions.assertThat(grace).map(StepInWindow::untilMs).contains(death + RULE.stepInGraceMs());
        Assertions.assertThat(grace).map(StepInWindow::defendedDied).contains(true);
        Assertions.assertThat(SelfDefenceResolver.stepInWindow(killed, told, 0, death + 12_000L, RULE)).isEmpty();
    }
}
