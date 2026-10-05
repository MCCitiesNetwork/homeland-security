package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Whether a killing counts as self-defence decides whether it is prosecuted at all. The old rule
 * read the first punch of the whole fight, so in a brawl that opened with two strangers trading
 * blows, two uninvolved people decided the verdict.
 */
class SelfDefenceResolverTest {

    /**
     * The shipped window and share, with defending others switched on so the step-in rule is
     * exercised. It ships off; {@link #NO_DEFENDING_OTHERS} is the shipped rule as it is.
     */
    private static final AttributionRule RULE =
            new AttributionRule(AttributionRule.DEFAULT.windowMs(), AttributionRule.DEFAULT.fairShareFraction(), true);

    @Test
    void theDeceasedStruckTheirKillerFirst() {
        FightDto brawl = fight().melee(BOB, ALICE).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }

    @Test
    void theKillerStruckFirst() {
        FightDto brawl = fight().melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("the first punch of the brawl belongs to two other people")
    void strangersOpeningTheBrawlDoNotDecideThisVerdict() {
        // The exact shape of the bug. CARL swings at DANA first, so under the old rule the verdict
        // for BOB's death was read off an exchange BOB was not part of.
        FightDto brawl = fight()
                .melee(CARL, DANA)
                .melee(DANA, CARL)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE))
                .as("ALICE struck BOB first, so this is not self-defence, whatever CARL and DANA did")
                .isFalse();
    }

    @Test
    @DisplayName("an earlier death of the same player closes the window")
    void anEarlierDeathClosesTheWindow() {
        // BOB dies twice in one fight. The exchange before the first death cannot decide the second.
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE))
                .as("the second killing is judged on its own exchange, in which ALICE struck first")
                .isFalse();
    }

    // ---- the exchange: an unbroken run of blows between the two, however long it lasts ----

    @Test
    @DisplayName("a fight that never stopped is judged from its first blow, however long it ran")
    void aLongUnbrokenFightIsJudgedFromItsOpeningBlow() {
        // ALICE opens on BOB and they trade blows for 45 seconds until BOB kills them. Cut at a flat
        // 30 seconds back from the death, ALICE's opening blow fell outside, and whichever blow came
        // next was read as the start - here one of BOB's, so BOB was charged for a fight ALICE began.
        Fights exchange = fight().melee(ALICE, BOB);
        for (int round = 0; round < 22; round++) {
            exchange.melee(BOB, ALICE).melee(ALICE, BOB);
        }
        FightDto brawl = exchange.kill(BOB, ALICE).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, ALICE, RULE))
                .as("ALICE struck first and the two never stopped, so BOB was defending themselves")
                .isTrue();
    }

    @Test
    @DisplayName("the lull that ends an exchange is measured between blows, not back from the death")
    void shortLullsDoNotBreakTheExchange() {
        // ALICE's opening blow is 42 seconds before the death, but neither pause between the two of
        // them reached the window, so it is still one exchange and ALICE still started it.
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .pause(20)
                .melee(BOB, ALICE)
                .pause(20)
                .kill(BOB, ALICE)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a lull longer than the window ends the exchange")
    void aLongLullEndsTheExchange() {
        // ALICE punches BOB and leaves it there. A minute later BOB goes after ALICE and kills them:
        // a new exchange, and BOB started it.
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .pause(60)
                .melee(BOB, ALICE)
                .kill(BOB, ALICE)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("blows traded long before the death belong to an exchange that has ended")
    void aParticipantWhoLeftLongBeforeTheDeathIsNotInTheExchange() {
        // BOB opens on CARL, who hits back and walks off. Forty seconds later ALICE kills BOB. What
        // passed between BOB and CARL ended well before the exchange that killed BOB began.
        FightDto brawl = fight()
                .melee(BOB, CARL)
                .melee(CARL, BOB)
                .pause(40)
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, CARL, RULE)).isFalse();
        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }

    @Test
    void killedByAMobIsNotSelfDefence() {
        FightDto brawl = fight().melee(BOB, ALICE).mobKill(BOB, "ZOMBIE").build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void noLethalHitOnTheDeceased() {
        FightDto brawl = fight().melee(BOB, ALICE).melee(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a miss inside the window is still a first strike")
    void aMissInsideTheWindowStillStartsTheExchange() {
        // BOB's arrow never landed, but firing on ALICE started something whether or not it connected.
        // Judging otherwise let a shooter who missed once, then was killed before a second shot, land
        // the murder verdict on whoever stopped them.
        FightDto brawl = fight().miss(BOB, ALICE).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("a miss does not make the shooter a suspect or a killing blow")
    void aMissNeverBecomesTheKillingBlow() {
        // ALICE's shot at BOB never landed, so it cannot be read as the hit that killed him even
        // though it now counts toward who started the exchange.
        FightDto brawl = fight().miss(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    // ---- defending somebody else ----

    @Test
    @DisplayName("stepping in against somebody attacking a third person is defence")
    void steppingInForSomebodyTheDeceasedAttackedIsDefence() {
        // BOB opens on CARL. ALICE, whom BOB never touched, steps in and kills BOB. This used to be
        // murder: ALICE struck BOB first, and only the pair's own exchange was read.
        FightDto brawl = fight().melee(BOB, CARL).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isTrue();
        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("joining in against somebody who is defending themselves is not defence")
    void joiningAgainstSomebodyDefendingThemselvesIsNotDefence() {
        // CARL opens on BOB and BOB hits back. BOB is the one defending, so ALICE killing BOB is
        // joining CARL's attack.
        FightDto brawl = fight()
                .melee(CARL, BOB)
                .melee(BOB, CARL)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("an attack on somebody else that comes after stepping in defended nobody")
    void theDeceasedAttackingSomebodyOnlyAfterwardsIsNotDefence() {
        // ALICE opens on BOB before BOB goes for CARL, so ALICE started her own fight with BOB.
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .melee(BOB, CARL)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("stepping in after the attack on somebody else has ended is not defence")
    void steppingInAfterTheAttackEndedIsNotDefence() {
        // BOB hit CARL a minute ago and stopped. There was nobody left to defend when ALICE went for BOB.
        FightDto brawl = fight()
                .melee(BOB, CARL)
                .pause(60)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("a defender stays covered however long the fight with the attacker then runs")
    void theDefenceIsJudgedWhenTheyStepIn() {
        // BOB opens on CARL, ALICE steps in, and BOB and ALICE then fight for 40 seconds after BOB has
        // left CARL alone. Whether ALICE was defending is decided by what was happening when she
        // stepped in.
        Fights exchange = fight().melee(BOB, CARL).melee(ALICE, BOB);
        for (int round = 0; round < 20; round++) {
            exchange.melee(BOB, ALICE).melee(ALICE, BOB);
        }
        FightDto brawl = exchange.kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isTrue();
    }

    // ---- who is told they may step in: the notice has to be a promise the rule keeps ----

    @Test
    @DisplayName("a stranger told they may step in is judged as defending when they do")
    void aStrangerMayStepInAndIsCovered() {
        FightDto opening = fight().melee(BOB, CARL).build();
        FightDto afterwards = fight().melee(BOB, CARL).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.mayStepIn(opening, BOB, ALICE, RULE)).isTrue();
        assertThat(SelfDefenceResolver.wasDefending(afterwards, BOB, ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("somebody still trading blows with the attacker is not told, and would not be covered")
    void somebodyAlreadyFightingTheAttackerMayNotStepIn() {
        FightDto opening = fight().melee(ALICE, BOB).melee(BOB, ALICE).melee(BOB, CARL).build();
        FightDto afterwards = fight().melee(ALICE, BOB).melee(BOB, ALICE).melee(BOB, CARL).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.mayStepIn(opening, BOB, ALICE, RULE)).isFalse();
        assertThat(SelfDefenceResolver.wasDefending(afterwards, BOB, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("somebody whose fight with the attacker ended long ago is told, and is covered")
    void somebodyWhoseFightWithTheAttackerLapsedMayStepIn() {
        FightDto opening = fight().melee(ALICE, BOB).pause(60).melee(BOB, CARL).build();
        FightDto afterwards = fight().melee(ALICE, BOB).pause(60).melee(BOB, CARL).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.mayStepIn(opening, BOB, ALICE, RULE)).isTrue();
        assertThat(SelfDefenceResolver.wasDefending(afterwards, BOB, ALICE, RULE)).isTrue();
    }

    // ---- a server that does not let players step in for somebody else ----

    /** The shipped rule, which does not let players step in for somebody else. */
    private static final AttributionRule NO_DEFENDING_OTHERS = AttributionRule.DEFAULT;

    @Test
    @DisplayName("with defending others off, stepping in to save somebody is not defence, and nobody is told they may")
    void steppingInIsNotDefenceWhenDefendingOthersIsOff() {
        FightDto opening = fight().melee(BOB, CARL).build();
        FightDto afterwards = fight().melee(BOB, CARL).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.mayStepIn(opening, BOB, ALICE, NO_DEFENDING_OTHERS))
                .as("a notice promising cover the rule will not give")
                .isFalse();
        assertThat(SelfDefenceResolver.wasDefending(afterwards, BOB, ALICE, NO_DEFENDING_OTHERS)).isFalse();
        assertThat(SelfDefenceResolver.isSelfDefence(afterwards, BOB, NO_DEFENDING_OTHERS)).isFalse();
    }

    @Test
    @DisplayName("with defending others off, defending yourself still counts")
    void defendingYourselfStillCountsWhenDefendingOthersIsOff() {
        FightDto brawl = fight().melee(BOB, ALICE).kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, NO_DEFENDING_OTHERS)).isTrue();
        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, NO_DEFENDING_OTHERS)).isTrue();
    }

    @Test
    void theKillingBlowItselfIsInsideTheWindow() {
        // BOB's only strike on ALICE is simultaneous with nothing else: the whole window is the
        // killing blow, and BOB struck nobody, so there is no defence to find.
        FightDto brawl = fight().kill(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a lethal hit that did not land is not a killing blow")
    void aLethalHitThatMissedIsNotAKillingBlow() {
        // A record flagged lethal that never landed is contradictory data, not a killing, so there
        // is nothing to judge. Both this and DeathCause now read the killing blow through
        // LethalAttacks; they used to disagree about whether a miss could be one.
        FightDto brawl = fight().melee(BOB, ALICE).lethalMiss(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    @Test
    void theWholeFightBeingSomebodyElseIsNotSelfDefence() {
        FightDto brawl = fight().melee(CARL, DANA).kill(CARL, DANA).build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isFalse();
    }

    // ---- per-participant: the killer's verdict must not cover for anyone else ----

    /**
     * The three-player shape the per-pair question exists for: ALICE opens on BOB, BOB runs and
     * opens on CARL, CARL kills BOB. One death, two verdicts - CARL defended themselves and ALICE
     * did not - and the old case-level flag could only say one of them.
     */
    private static FightDto aliceOpensBobRunsCarlKills() {
        return fight()
                .melee(ALICE, BOB)
                .melee(BOB, CARL)
                .kill(CARL, BOB)
                .build();
    }

    @Test
    @DisplayName("the killer whom the deceased attacked first was defending themselves")
    void theKillerTheDeceasedOpenedOnWasDefendingThemselves() {
        assertThat(SelfDefenceResolver.wasDefending(aliceOpensBobRunsCarlKills(), BOB, CARL, RULE))
                .as("BOB struck CARL first, so CARL's kill is defence")
                .isTrue();
    }

    @Test
    @DisplayName("a participant who opened on the deceased is not covered by the killer's verdict")
    void aParticipantWhoOpenedOnTheDeceasedIsNotCovered() {
        assertThat(SelfDefenceResolver.wasDefending(aliceOpensBobRunsCarlKills(), BOB, ALICE, RULE))
                .as("ALICE struck BOB first, so nothing about CARL's defence is ALICE's")
                .isFalse();
    }

    @Test
    void theCaseLevelVerdictInThatFightIsTheKillers() {
        assertThat(SelfDefenceResolver.isSelfDefence(aliceOpensBobRunsCarlKills(), BOB, RULE))
                .as("the flag answers for the killing blow, which CARL dealt in defence")
                .isTrue();
    }

    @Test
    @DisplayName("no landed hit between the pair is no defence for either")
    void neverTradingAHitIsNotDefence() {
        // DANA was in the brawl but BOB never touched them and they never touched BOB.
        FightDto brawl = fight()
                .melee(DANA, CARL)
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, DANA, RULE)).isFalse();
    }

    @Test
    void aParticipantTheDeceasedOpenedOnIsDefendingEvenWithoutKilling() {
        // BOB opens on ALICE, ALICE hits back, CARL lands the kill. ALICE defended herself; CARL
        // stepped in against the man attacking her, which is defence too - the wanted award reads
        // wasDefending, so neither is charged a point.
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .melee(ALICE, BOB)
                .melee(CARL, BOB)
                .kill(CARL, BOB)
                .build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE)).isTrue();
        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, CARL, RULE)).isTrue();
    }

    @Test
    void withNoLethalHitNobodyWasDefendingThemselves() {
        FightDto brawl = fight().melee(BOB, ALICE).melee(ALICE, BOB).build();

        assertThat(SelfDefenceResolver.wasDefending(brawl, BOB, ALICE, RULE))
                .as("nobody died, so there is no killing for the verdict to be about")
                .isFalse();
    }

    @Test
    @DisplayName("launching somebody and being hit back in the air is not self-defence")
    void theLauncherIsNotClearedByASwingOnTheWayDown() {
        // The pull deals nothing, so the first damage between the two is BOB hitting back. Were the
        // pull not on record, BOB would read as having struck first and ALICE would walk.
        FightDto launch = fight()
                .pull(ALICE, BOB)
                .melee(BOB, ALICE)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(launch, BOB, RULE)).isFalse();
        assertThat(SelfDefenceResolver.wasDefending(launch, BOB, ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("knocking your attacker off a ledge is still defending yourself")
    void knockingYourAttackerIntoAHazardIsDefence() {
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .melee(ALICE, BOB)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        assertThat(SelfDefenceResolver.isSelfDefence(brawl, BOB, RULE)).isTrue();
    }
}
