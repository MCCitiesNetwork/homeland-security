package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Whether a killing counts as self-defence decides whether it is prosecuted at all. The old rule
 * read the first punch of the whole fight, so in a brawl that opened with two strangers trading
 * blows, two uninvolved people decided the verdict.
 */
class SelfDefenceResolverTest {

    /**
     * The shipped rule, which lets players step in for somebody else, so the step-in rule is
     * exercised. {@code AttributionRulesTest} holds that the constant is the shipped file.
     */
    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    private static final UUID WOLF = UUID.nameUUIDFromBytes("a-wolf".getBytes(StandardCharsets.UTF_8));

    @Test
    void theDeceasedStruckTheirKillerFirst() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    @Test
    void theKillerStruckFirst() {
        FightDto brawl = Fights.fight().melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("the first punch of the brawl belongs to two other people")
    void strangersOpeningTheBrawlDoNotDecideThisVerdict() {
        // The exact shape of the bug. CARL swings at DANA first, so under the old rule the verdict
        // for BOB's death was read off an exchange BOB was not part of.
        FightDto brawl = Fights.fight()
                .melee(Players.CARL, Players.DANA)
                .melee(Players.DANA, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE))
                .as("ALICE struck BOB first, so this is not self-defence, whatever CARL and DANA did")
                .isFalse();
    }

    @Test
    @DisplayName("an earlier death of the same player closes the window")
    void anEarlierDeathClosesTheWindow() {
        // BOB dies twice in one fight. The exchange before the first death cannot decide the second.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE))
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
        Fights exchange = Fights.fight().melee(Players.ALICE, Players.BOB);
        for (int round = 0; round < 22; round++) {
            exchange.melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB);
        }
        FightDto brawl = exchange.kill(Players.BOB, Players.ALICE).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.ALICE, RULE))
                .as("ALICE struck first and the two never stopped, so BOB was defending themselves")
                .isTrue();
    }

    @Test
    @DisplayName("the lull that ends an exchange is measured between blows, not back from the death")
    void shortLullsDoNotBreakTheExchange() {
        // ALICE's opening blow is 42 seconds before the death, but neither pause between the two of
        // them reached the window, so it is still one exchange and ALICE still started it.
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .pause(20)
                .melee(Players.BOB, Players.ALICE)
                .pause(20)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a lull longer than the window ends the exchange")
    void aLongLullEndsTheExchange() {
        // ALICE punches BOB and leaves it there. A minute later BOB goes after ALICE and kills them:
        // a new exchange, and BOB started it.
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .pause(60)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("blows traded long before the death belong to an exchange that has ended")
    void aParticipantWhoLeftLongBeforeTheDeathIsNotInTheExchange() {
        // BOB opens on CARL, who hits back and walks off. Forty seconds later ALICE kills BOB. What
        // passed between BOB and CARL ended well before the exchange that killed BOB began.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.CARL, Players.BOB)
                .pause(40)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.CARL, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    @Test
    void killedByAMobIsNotSelfDefence() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).mobKill(Players.BOB, "ZOMBIE").build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    void noLethalHitOnTheDeceased() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a miss inside the window is still a first strike")
    void aMissInsideTheWindowStillStartsTheExchange() {
        // BOB's arrow never landed, but firing on ALICE started something whether or not it connected.
        // Judging otherwise let a shooter who missed once, then was killed before a second shot, land
        // the murder verdict on whoever stopped them.
        FightDto brawl = Fights.fight().miss(Players.BOB, Players.ALICE).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("a miss does not make the shooter a suspect or a killing blow")
    void aMissNeverBecomesTheKillingBlow() {
        // ALICE's shot at BOB never landed, so it cannot be read as the hit that killed him even
        // though it now counts toward who started the exchange.
        FightDto brawl = Fights.fight().miss(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    // ---- defending somebody else ----

    @Test
    @DisplayName("stepping in against somebody attacking a third person is defence")
    void steppingInForSomebodyTheDeceasedAttackedIsDefence() {
        // BOB opens on CARL. ALICE, whom BOB never touched, steps in and kills BOB. This used to be
        // murder: ALICE struck BOB first, and only the pair's own exchange was read.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("stepping in without having been told is joining a fight, not defence")
    void steppingInWithoutBeingToldIsNotDefence() {
        // The same fight, but ALICE was not near enough to be told when BOB opened on CARL. The
        // rule used to clear her from any distance, so it kept a promise nobody had made her.
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.CARL).melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("being told about one victim is no cover for stepping in over another")
    void aNoticeCoversOnlyThePersonItNamed() {
        // ALICE was told she may defend DANA. BOB then opens on CARL, with ALICE out of earshot.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.DANA).told(Players.BOB, Players.DANA, Players.ALICE)
                .pause(60)
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("joining in against somebody who is defending themselves is not defence")
    void joiningAgainstSomebodyDefendingThemselvesIsNotDefence() {
        // CARL opens on BOB and BOB hits back. BOB is the one defending, so ALICE killing BOB is
        // joining CARL's attack.
        FightDto brawl = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("an attack on somebody else that comes after stepping in defended nobody")
    void theDeceasedAttackingSomebodyOnlyAfterwardsIsNotDefence() {
        // ALICE opens on BOB before BOB goes for CARL, so ALICE started her own fight with BOB.
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("stepping in after the attack on somebody else has ended is not defence")
    void steppingInAfterTheAttackEndedIsNotDefence() {
        // BOB hit CARL a minute ago and stopped. There was nobody left to defend when ALICE went for BOB.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .pause(60)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("a defender stays covered however long the fight with the attacker then runs")
    void theDefenceIsJudgedWhenTheyStepIn() {
        // BOB opens on CARL, ALICE steps in, and BOB and ALICE then fight for 40 seconds after BOB has
        // left CARL alone. Whether ALICE was defending is decided by what was happening when she
        // stepped in.
        Fights exchange = Fights.fight().melee(Players.BOB, Players.CARL).told(Players.BOB, Players.CARL, Players.ALICE).melee(Players.ALICE, Players.BOB);
        for (int round = 0; round < 20; round++) {
            exchange.melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB);
        }
        FightDto brawl = exchange.kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a pet and its owner are one side ----

    @Test
    @DisplayName("somebody whose wolf bit first started it, and is not defending because they were hit back")
    void anOwnerWhoseWolfStruckFirstStartedIt() {
        // Read under the wolf, the first blow between ALICE and BOB was BOB's.
        FightDto brawl = Fights.fight()
                .petBite(WOLF, Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .petKill(WOLF, Players.ALICE, Players.BOB, 6.0D)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("somebody attacked first, whose wolf then kills the attacker, was defending")
    void anOwnerAttackedFirstIsDefendingWhenTheirWolfKills() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).petKill(WOLF, Players.ALICE, Players.BOB, 6.0D).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("striking somebody's wolf is striking them: a wolf that kills its attacker was defending")
    void strikingAPetIsStrikingItsOwner() {
        FightDto brawl = Fights.fight()
                .hitOnPet(Players.BOB, WOLF, Players.ALICE)
                .petBite(WOLF, Players.ALICE, Players.BOB, 4.0D)
                .petKill(WOLF, Players.ALICE, Players.BOB, 6.0D)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("killing somebody's dog that bit first is defence: the dog's bites are the dog's when the dog is who died")
    void killingAPetThatAttackedFirstIsDefence() {
        // The deceased is the wolf. Its bites carry BOB as owner, and read as BOB's they were not
        // the deceased's, so nobody the wolf attacked could be defending against it.
        FightDto brawl = Fights.fight().petBite(WOLF, Players.BOB, Players.ALICE, 4.0D).melee(Players.ALICE, WOLF).kill(Players.ALICE, WOLF).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, WOLF, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, WOLF, RULE)).isTrue();
    }

    @Test
    @DisplayName("killing somebody's dog unprovoked is not defence")
    void killingAPetThatDidNothingIsNotDefence() {
        FightDto brawl = Fights.fight().melee(Players.ALICE, WOLF).petBite(WOLF, Players.BOB, Players.ALICE, 4.0D).kill(Players.ALICE, WOLF).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, WOLF, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("striking a wolf that never bites back is still striking its owner")
    void strikingAPetThatNeverStruckIsStrikingItsOwner() {
        // The owner was once known only from the wolf's own bites, so this was not defence.
        FightDto brawl = Fights.fight().hitOnPet(Players.BOB, WOLF, Players.ALICE).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a lawful blow starts nothing ----

    @Test
    @DisplayName("a blow struck inside a duel started nothing: killing them after it ends is not defence")
    void aLawfulBlowStartsNothing() {
        // BOB hit first, inside the duel. The duel ended, and ALICE killed him. Read as an opening
        // blow, BOB's duel hit cleared her.
        FightDto brawl = Fights.fight()
                .lawfulHitFor(Players.BOB, Players.ALICE, 4.0D)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a blow struck after the duel ended is an attack like any other")
    void aBlowAfterTheDuelIsAnAttack() {
        FightDto brawl = Fights.fight()
                .lawfulHitFor(Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a consent or place blow opens the exchange; a duel's does not ----

    @Test
    @DisplayName("a player who consented to being killed and struck back was defending themselves")
    void aConsentingPlayerWhoStrikesBackIsDefending() {
        // The report: BOB had consent on. ALICE attacked him, he hit back and killed her.
        FightDto fight = Fights.fight()
                .consentHitFor(Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a hit in a place that makes no case still opens the exchange it carries out of")
    void aPlaceHitOpensTheExchange() {
        FightDto fight = Fights.fight()
                .lawfulAttackFor(Players.ALICE, Players.BOB, 4.0D, Lawfulness.PLACE)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("stored before the reason: lawful one way only reads as consent")
    void anUnknownOneSidedHitReadsAsConsent() {
        // A fight as production stores it: one side's hits lawful, the other's not.
        FightDto fight = Fights.fight()
                .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("stored before the reason: lawful both ways reads as a duel, and the kill after it is charged")
    void anUnknownTwoSidedHitReadsAsADuel() {
        FightDto fight = Fights.fight()
                .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
                .unknownHitFor(Players.BOB, Players.ALICE, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a one-sided duel is still a duel: the kill after it ends is charged")
    void aOneSidedDuelOpensNothing() {
        FightDto fight = Fights.fight()
                .lawfulHitFor(Players.ALICE, Players.BOB, 4.0D)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    // ---- who is told they may step in: the notice has to be a promise the rule keeps ----

    @Test
    @DisplayName("a stranger told they may step in is judged as defending when they do")
    void aStrangerMayStepInAndIsCovered() {
        FightDto opening = Fights.fight().melee(Players.BOB, Players.CARL).build();
        FightDto afterwards = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("somebody still trading blows with the attacker is not told, and would not be covered")
    void somebodyAlreadyFightingTheAttackerMayNotStepIn() {
        FightDto opening = Fights.fight().melee(Players.ALICE, Players.BOB).melee(Players.BOB, Players.ALICE).melee(Players.BOB, Players.CARL).build();
        FightDto afterwards = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("somebody whose fight with the attacker ended long ago is told, and is covered")
    void somebodyWhoseFightWithTheAttackerLapsedMayStepIn() {
        FightDto opening = Fights.fight().melee(Players.ALICE, Players.BOB).pause(60).melee(Players.BOB, Players.CARL).build();
        FightDto afterwards = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .pause(60)
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("somebody attacking the victim themselves is not told they may defend them")
    void somebodyAttackingTheVictimMayNotStepInForThem() {
        FightDto opening = Fights.fight().melee(Players.ALICE, Players.CARL).melee(Players.BOB, Players.CARL).build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE))
                .as("Alice is hitting Carl herself; Bob joining in does not make her Carl's defender")
                .isFalse();
    }

    @Test
    @DisplayName("somebody who joins in against the victim after being told is not covered as their defender")
    void somebodyWhoJoinedInAgainstTheVictimIsNotTheirDefender() {
        FightDto afterwards = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, RULE))
                .as("Alice hit Carl herself after the notice, so she did not step in to defend him")
                .isFalse();
    }

    @Test
    @DisplayName("a notice from before the fix does not clear somebody who was hitting the one they say they defended")
    void anOldNoticeDoesNotClearTheVictimsOwnAttacker() {
        // Alice is hitting Carl. Bob joins in, and Alice was told she may defend Carl, as she used
        // to be. She kills Bob. She was no defender of Carl's.
        FightDto fight = Fights.fight().melee(Players.ALICE, Players.CARL).melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("somebody whose own fight with the one they defend ended long ago is still cleared")
    void aLapsedFightWithTheDefendedStillClears() {
        FightDto fight = Fights.fight().melee(Players.ALICE, Players.CARL).pause(60).melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("somebody whose fight with the victim ended long ago is told they may defend them")
    void somebodyWhoseFightWithTheVictimLapsedMayStepIn() {
        FightDto opening = Fights.fight().melee(Players.ALICE, Players.CARL).pause(60).melee(Players.BOB, Players.CARL).build();
        FightDto afterwards = Fights.fight()
                .melee(Players.ALICE, Players.CARL)
                .pause(60)
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a server that does not let players step in for somebody else ----

    /** The shipped rule with that switched off, as a server may write it. */
    private static final AttributionRule NO_DEFENDING_OTHERS =
            new AttributionRule(AttributionRule.DEFAULT.windowMs(), AttributionRule.DEFAULT.fairShareFraction(), false);

    @Test
    @DisplayName("with defending others off, stepping in to save somebody is not defence, and nobody is told they may")
    void steppingInIsNotDefenceWhenDefendingOthersIsOff() {
        FightDto opening = Fights.fight().melee(Players.BOB, Players.CARL).build();
        FightDto afterwards = Fights.fight().melee(Players.BOB, Players.CARL).melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, NO_DEFENDING_OTHERS))
                .as("a notice promising cover the rule will not give")
                .isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(afterwards, Players.BOB, Players.ALICE, NO_DEFENDING_OTHERS)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(afterwards, Players.BOB, NO_DEFENDING_OTHERS)).isFalse();
    }

    @Test
    @DisplayName("with defending others off, defending yourself still counts")
    void defendingYourselfStillCountsWhenDefendingOthersIsOff() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, NO_DEFENDING_OTHERS)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, NO_DEFENDING_OTHERS)).isTrue();
    }

    @Test
    void theKillingBlowItselfIsInsideTheWindow() {
        // BOB's only strike on ALICE is simultaneous with nothing else: the whole window is the
        // killing blow, and BOB struck nobody, so there is no defence to find.
        FightDto brawl = Fights.fight().kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("a lethal hit that did not land is not a killing blow")
    void aLethalHitThatMissedIsNotAKillingBlow() {
        // A record flagged lethal that never landed is contradictory data, not a killing, so there
        // is nothing to judge. Both this and DeathCause now read the killing blow through
        // LethalAttacks; they used to disagree about whether a miss could be one.
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).lethalMiss(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    void theWholeFightBeingSomebodyElseIsNotSelfDefence() {
        FightDto brawl = Fights.fight().melee(Players.CARL, Players.DANA).kill(Players.CARL, Players.DANA).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    // ---- per-participant: the killer's verdict must not cover for anyone else ----

    /**
     * The three-player shape the per-pair question exists for: ALICE opens on BOB, BOB runs and
     * opens on CARL, CARL kills BOB. One death, two verdicts - CARL defended themselves and ALICE
     * did not - and the old case-level flag could only say one of them.
     */
    private static FightDto aliceOpensBobRunsCarlKills() {
        return Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.CARL, Players.BOB)
                .build();
    }

    @Test
    @DisplayName("the killer whom the deceased attacked first was defending themselves")
    void theKillerTheDeceasedOpenedOnWasDefendingThemselves() {
        Assertions.assertThat(SelfDefenceResolver.wasDefending(aliceOpensBobRunsCarlKills(), Players.BOB, Players.CARL, RULE))
                .as("BOB struck CARL first, so CARL's kill is defence")
                .isTrue();
    }

    @Test
    @DisplayName("a participant who opened on the deceased is not covered by the killer's verdict")
    void aParticipantWhoOpenedOnTheDeceasedIsNotCovered() {
        Assertions.assertThat(SelfDefenceResolver.wasDefending(aliceOpensBobRunsCarlKills(), Players.BOB, Players.ALICE, RULE))
                .as("ALICE struck BOB first, so nothing about CARL's defence is ALICE's")
                .isFalse();
    }

    @Test
    void theCaseLevelVerdictInThatFightIsTheKillers() {
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(aliceOpensBobRunsCarlKills(), Players.BOB, RULE))
                .as("the flag answers for the killing blow, which CARL dealt in defence")
                .isTrue();
    }

    @Test
    @DisplayName("no landed hit between the pair is no defence for either")
    void neverTradingAHitIsNotDefence() {
        // DANA was in the brawl but BOB never touched them and they never touched BOB.
        FightDto brawl = Fights.fight()
                .melee(Players.DANA, Players.CARL)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.DANA, RULE)).isFalse();
    }

    @Test
    void aParticipantTheDeceasedOpenedOnIsDefendingEvenWithoutKilling() {
        // BOB opens on ALICE, ALICE hits back, CARL lands the kill. ALICE defended herself; CARL
        // stepped in against the man attacking her, which is defence too - the wanted award reads
        // wasDefending, so neither is charged a point.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .told(Players.BOB, Players.ALICE, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.CARL, RULE)).isTrue();
    }

    @Test
    @DisplayName("with nothing on record that killed them, the case is not self-defence, whoever struck first")
    void withNoLethalHitTheCaseIsNotSelfDefence() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isFalse();
    }

    @Test
    void withNoLethalHitNobodyWasDefendingThemselves() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).melee(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE))
                .as("nobody died, so there is no killing for the verdict to be about")
                .isFalse();
    }

    @Test
    @DisplayName("launching somebody and being hit back in the air is not self-defence")
    void theLauncherIsNotClearedByASwingOnTheWayDown() {
        // The pull deals nothing, so the first damage between the two is BOB hitting back. Were the
        // pull not on record, BOB would read as having struck first and ALICE would walk.
        FightDto launch = Fights.fight()
                .pull(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(launch, Players.BOB, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(launch, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("knocking your attacker off a ledge is still defending yourself")
    void knockingYourAttackerIntoAHazardIsDefence() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.BOB, RULE)).isTrue();
    }

    // ---- an exchange begins after whichever of the two last died ----

    @Test
    @DisplayName("the killer opened on her in a life that ended, and that exchange was still going: dying did not wipe it out")
    void theKillersEarlierLifeIsJudgedToo() {
        // Bob and Alice trade blows, Bob striking first. Carl kills Bob, and the fight goes on. Alice
        // opens on the Bob who came back, and he kills her. He started it in the life that ended.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.ALICE, RULE))
                .as("in Bob's new life Alice struck first, but in the one before he did")
                .isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("the killer's earlier life decides nothing once its exchange with her was over: a lull longer than the window")
    void theKillersEarlierLifeThatWasOverDecidesNothing() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .pause(40)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(brawl, Players.ALICE, RULE))
                .as("in Bob's new life Alice struck first")
                .isTrue();
    }

    @Test
    @DisplayName("P7 F1: a bystander who opened on the attacker and died is not told in her new life: her exchange is still going")
    void p7ABystanderWhoOpenedOnTheAttackerIsNotToldInHerNextLife() {
        FightDto opening = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .pause(3)
                .melee(Players.BOB, Players.CARL)
                .build();
        FightDto steppedIn = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .pause(3)
                .melee(Players.BOB, Players.CARL)
                .toldIn(Players.BOB, 0, Players.CARL, 0, Players.ALICE, 1)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(steppedIn, Players.BOB, Players.ALICE, RULE))
                .as("told, she would not be cleared: she opened on him in a life whose exchange is still going").isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).as("so she is not told").isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, 1, RULE)).isFalse();
    }

    /**
     * P7h: Alice strikes Bob's wolf; a zombie kills Bob; Bob, back, shoots Carl. Were Alice told, her
     * blow on Bob would carry his wolf's fight on into the life he came back to, the fight she opened:
     * she would not be cleared, so she is not told.
     */
    @Test
    @DisplayName("P7h: a bystander whose step-in would carry on a wolf's fight she opened is not told")
    void p7hAStepInThatCarriesOnAWolfsFightSheOpenedIsNotPromised() {
        FightDto opening = Fights.fight()
                .hitOnPet(Players.ALICE, REX, Players.BOB)
                .mobKillFor(Players.BOB, "ZOMBIE", 2.0)
                .shot(Players.BOB, Players.CARL)
                .build();
        FightDto steppedIn = Fights.fight()
                .hitOnPet(Players.ALICE, REX, Players.BOB)
                .mobKillFor(Players.BOB, "ZOMBIE", 2.0)
                .shot(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(steppedIn, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, 0, RULE)).isFalse();
    }

    /** Bob attacks Carl and Carl kills him; an arrow Bob loosed before lands on Carl. Nobody is told they may step in against it. */
    @Test
    @DisplayName("harm left behind by somebody who has died tells nobody they may step in, nor its target that they may defend themselves")
    void harmLeftBehindPromisesNothing() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .kill(Players.CARL, Players.BOB)
                .shot(Players.BOB, Players.CARL).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(fight, Players.BOB, Players.CARL, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(fight, Players.BOB, Players.CARL, Players.ALICE, 0, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(fight, Players.BOB, RULE)).isFalse();
    }

    /**
     * Q3, the seventh review, case 3. Alice's wolf bites Bob; Bob's wolf bites Carl; thirty seconds
     * on, Alice hits Carl. Bob is trading blows with Carl, the one he would defend, so he is not told,
     * though striking Alice dead at that moment would clear him on another ground.
     */
    @Test
    @DisplayName("Q3: a bystander trading blows with the victim is not told, whatever else would clear him at that moment")
    void q3ABystanderTradingWithTheVictimIsNotTold() {
        UUID alicesWolf = UUID.nameUUIDFromBytes("alices-wolf".getBytes(StandardCharsets.UTF_8));
        FightDto fight = Fights.fight()
                .pause(2)
                .petBite(alicesWolf, Players.ALICE, Players.BOB, 2.0)
                .petBite(REX, Players.BOB, Players.CARL, 2.0)
                .pause(28)
                .melee(Players.ALICE, Players.CARL)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(fight, Players.ALICE, Players.CARL, Players.BOB, 0, RULE)).isFalse();
    }

    /**
     * Q4, the seventh review. Dana kills Alice's wolf; three seconds on, Carl shoots at Alice. Dana is
     * trading blows with Alice, the one she would defend, so she is not told she may defend her.
     */
    @Test
    @DisplayName("Q4: somebody who killed the victim's wolf a moment before is not told she may defend the victim")
    void q4ABystanderWhoStruckTheVictimsWolfIsNotTold() {
        UUID alicesWolf = UUID.nameUUIDFromBytes("alices-wolf".getBytes(StandardCharsets.UTF_8));
        FightDto fight = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .petKilled(Players.DANA, alicesWolf, Players.ALICE)
                .pause(2)
                .miss(Players.CARL, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(fight, Players.CARL, Players.ALICE, Players.DANA, 0, RULE)).isFalse();
    }

    /**
     * Bob attacks Carl and dies where the fight holds no blow for it; the fight is told. An arrow Bob
     * loosed before lands on Carl. It is harm left behind, by the life the fight holds, though no hit
     * shows Bob in a later life: nobody is told anything of it.
     */
    @Test
    @DisplayName("harm left behind before a death the fight holds no blow for promises nothing, by the life the fight holds")
    void harmLeftBehindBeforeAnUnseenDeathPromisesNothing() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .shot(Players.BOB, Players.CARL)
                .build().attacks());
        FightDtoImp live = FightDtoImp.start(hits.getFirst().timestamp(), UUID.randomUUID());
        live.addAttack(hits.get(0));
        live.lifeEnded(Players.BOB, 0, hits.get(0).timestamp().toEpochMilliUtc());
        live.addAttack(hits.get(1));

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(live, Players.BOB, Players.CARL, Players.ALICE, 0, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(live, Players.BOB, RULE)).isFalse();
    }

    /** P7, the victim's side: Alice opened on Bob and died; back, Bob opens on her. She is not told she may defend herself. */
    @Test
    @DisplayName("P7: a victim who opened on her attacker in a life whose exchange is still going is not told she may defend herself")
    void p7AVictimWhoOpenedOnTheAttackerIsNotPromisedSelfDefence() {
        FightDto opening = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .pause(3)
                .melee(Players.BOB, Players.ALICE)
                .build();
        FightDto struckBack = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .pause(3)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(struckBack, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(opening, Players.BOB, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayDefendThemselves(
                Fights.fight().melee(Players.BOB, Players.ALICE).build(), Players.BOB, RULE)).as("attacked first, she may").isTrue();
    }

    @Test
    @DisplayName("a bystander who fought the victim before dying is told again in their new life")
    void aBystandersEarlierDeathEndsTheirFightWithTheVictim() {
        FightDto opening = Fights.fight()
                .melee(Players.ALICE, Players.CARL)
                .kill(Players.DANA, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.BOB, Players.CARL, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("what the deceased did to somebody in that somebody's earlier life does not make a defender")
    void theDefendedsEarlierDeathEndsTheAttackOnThem() {
        // Bob opened on Carl, and Alice was told. Dana kills Carl. The Carl who came back opens on Bob,
        // and Alice joins in and kills Bob. Bob was attacking nobody in Carl's new life.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .kill(Players.DANA, Players.CARL)
                .melee(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("a defender's own earlier fight with the one they defend does not count against them")
    void theDefendersEarlierDeathEndsTheirFightWithTheDefended() {
        // Alice hit Carl and then died. Back again, she is told Bob is attacking Carl, steps in and kills
        // Bob. Her blow on Carl was in a life that is over.
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.CARL)
                .kill(Players.DANA, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("stepping in longer than the grace after the defended has died defends nobody, though the notice is kept")
    void aStepInAfterTheDefendedDiedIsNotDefence() {
        // Bob attacks Carl, Alice is told, Bob kills Carl. Only eleven seconds later does Alice go for
        // Bob, and she kills him.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .kill(Players.BOB, Players.CARL)
                .pause(11)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("the deceased attacks somebody again in the life they came back to: stepping in for that life is defence")
    void aStepInForTheDefendedsNextLifeIsDefence() {
        // Bob attacks Carl, and a zombie kills Carl. Carl comes back and Bob attacks him again; Alice is
        // told and steps in, and kills Bob. Carl's first life was over, his second was being attacked.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a notice tells one life of each of the three, and proves a step-in of that life alone ----

    /**
     * Bob attacks Carl, and Alice is told. She steps in and Bob kills her. Back, she is attacked by
     * Bob, hits back and kills him. Her first life's exchange with him was still going: the notice
     * told that life of hers, so its step-in is proved, and she was defending in both.
     */
    @Test
    @DisplayName("stepped in while told, died, came back: the life that ended is proved by its own notice, and she is cleared")
    void aStepInOfALifeThatEndedIsProvedByItsNotice() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("told in one life, stepping in only in the next without being told again: not defence")
    void aNoticeOfALifeThatEndedProvesNothingOfTheNext() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("told again in the life she came back to, stepping in there is defence")
    void toldAgainInTheNextLife() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .mobKillFor(Players.ALICE, "ZOMBIE", 20.0)
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a notice naming the defended's life that ended does not clear a step-in for their next life")
    void aNoticeOfTheDefendedsEndedLifeDoesNotCoverTheNext() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("a notice that says nothing of lives proves no step-in in a fight recorded with them")
    void aNoticeWithoutLivesProvesNothingInARecordedFight() {
        FightDtoImp brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();
        brawl.addStepInNotice(new StepInNotice(Players.BOB, Players.CARL, Players.ALICE, 0L));

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("a notice of the attacker's life that ended proves no step-in against the life he came back to")
    void aNoticeOfTheAttackersEndedLifeDoesNotCoverTheNext() {
        FightDto brawl = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.CARL)
                .toldIn(Players.BOB, 0, Players.CARL, 0, Players.ALICE, 0)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("stepping in while the defended lived is defence, though the defended has died since")
    void aStepInWhileTheDefendedLivedIsDefence() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(brawl, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    // ---- a hit is of the life its harm was begun in ----

    private static final UUID REX = UUID.nameUUIDFromBytes("rex".getBytes(StandardCharsets.UTF_8));

    /** Dana opens on Bob, who hits back with a Fire Aspect blade. Dana kills Bob; his fire burns on. */
    private static Fights danaOpensAndKillsBob() {
        return Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.DANA, Players.BOB);
    }

    @Test
    @DisplayName("Dana opens on Bob, Bob sets her alight, Dana kills Bob, and she burns to death: Bob was defending himself")
    void aBurnLeftBehindIsJudgedInTheLifeItWasLitIn() {
        FightDto fight = danaOpensAndKillsBob()
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isTrue();
    }

    @Test
    @DisplayName("the same, with Bob back and struck again by Dana while she still burns")
    void aBurnLeftBehindIsJudgedThereThoughTheyFightAgain() {
        FightDto fight = danaOpensAndKillsBob()
                .melee(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("Bob back and striking Dana first, while his old fire still burns in her: his new life is judged, and he struck first in it")
    void harmInThePresentLifeDecidesThoughTheBurnKills() {
        FightDto fight = danaOpensAndKillsBob()
                .melee(Players.BOB, Players.DANA)
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE))
                .as("he came back and went for her: what he did in the life he is living decides")
                .isFalse();
    }

    @Test
    @DisplayName("Bob back and opening on Dana with a bow, his arrow killing her: in his new life he struck first")
    void aNewLifesOpeningBlowIsTheNewLifes() {
        FightDto fight = danaOpensAndKillsBob()
                .shot(Players.BOB, Players.DANA)
                .shotKill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("an arrow Bob loosed before Dana killed him, landing after: he was defending himself")
    void anArrowInFlightIsOfTheLifeItWasLoosedIn() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .shotKill(Players.BOB, Players.DANA).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("TNT Bob lit before Dana killed him, going off after: he was defending himself")
    void litTntIsOfTheLifeItWasLitIn() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .blastKillFor(Players.BOB, Players.DANA, 12.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("a cloud Bob's potion spread before Dana killed him: he was defending himself")
    void aCloudIsOfTheLifeItWasSpreadIn() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .cloudKillFor(Players.BOB, Players.DANA, 6.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("Bob's wolf fighting on for him after Dana killed him: he was defending himself")
    void aWolfFightingOnIsOfItsOwnersLifeThatEnded() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 3.0)
                .kill(Players.DANA, Players.BOB)
                .petKill(REX, Players.BOB, Players.DANA, 3.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("harm left behind starts nothing in the next life: Dana opening on the Bob who came back is her opening there")
    void harmLeftBehindStartsNothingInTheNextLife() {
        // Dana opens on Bob, who sets her alight; Carl kills Bob, his burn ticks on in her, then Dana
        // opens on the Bob who came back and he kills her. He defended himself in both lives.
        FightDto defendedInBoth = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.CARL, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .build();
        // The same, but Bob opened on Dana in the life that ended.
        FightDto openedInTheFirst = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.CARL, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(defendedInBoth, Players.DANA, RULE))
                .as("the burn tick after his death is not Bob striking first in his new life")
                .isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(openedInTheFirst, Players.DANA, RULE))
                .as("he started it in the life that ended, and it was still going")
                .isFalse();
    }

    // ---- a fight stored before lives were kept is judged as it always was ----

    /**
     * The shape found in stored cases: Dana hit Kai first, then Kai's own death is stamped a second
     * before his killing blow on Dana. A row from before lives were kept has no order to trust around
     * a death inside a second or two.
     */
    private static Fights killedJustAfterTheirOwnDeath() {
        return Fights.fight()
                .melee(Players.DANA, Players.EVE)
                .melee(Players.EVE, Players.DANA)
                .fallKill(Players.EVE, 1.0)
                .kill(Players.EVE, Players.DANA);
    }

    @Test
    @DisplayName("stored before lives were kept: the killer's own death a second before his blow does not cut his exchange")
    void aFightWithoutLivesIsCutOnlyAtTheDeceasedsDeath() {
        FightDto fight = killedJustAfterTheirOwnDeath().livesNotRecorded().build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).as("Dana struck first").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.EVE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a killing blow that says nothing of lives is judged as before lives were kept, whatever the other hits say")
    void aKillingBlowWithoutLivesIsNotRecorded() {
        FightDto fight = killedJustAfterTheirOwnDeath().notRecorded().build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).as("Dana struck first").isTrue();
    }

    @Test
    @DisplayName("recorded with lives, the same fight is judged by them: in Eve's new life her blow was the first")
    void theSameFightWithLivesIsJudgedByThem() {
        FightDto fight = killedJustAfterTheirOwnDeath().build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("a bystander's earlier death cuts nothing in a fight stored before lives were kept")
    void mayStepInWithoutLivesIsAsBefore() {
        FightDto withLives = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .build();
        FightDto without = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.ALICE)
                .melee(Players.BOB, Players.CARL)
                .livesNotRecorded()
                .build();

        // With lives she is not told either, for another reason: she opened on Bob in the life that
        // ended, and that exchange is still going.
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(withLives, Players.BOB, Players.CARL, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.mayStepIn(without, Players.BOB, Players.CARL, Players.ALICE, RULE)).isFalse();
    }

    // ---- each participant judged in the life their harm on the deceased was begun in ----

    @Test
    @DisplayName("Bob opens on Dana and sets her alight, Dana kills Bob, his fire kills her: he struck first in that life")
    void harmLeftBehindByTheOneWhoStruckFirstIsNoDefence() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isFalse();
    }

    @Test
    @DisplayName("the same fight read for Bob's death: Dana killed the one who opened on her, and was defending herself")
    void theOtherDeathOfThatFightIsJudgedOnItsOwn() {
        FightDto atBobsDeath = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(atBobsDeath, Players.BOB, RULE)).isTrue();
    }

    /**
     * Two deaths of Bob's. TNT he lit in his first life, two deaths before it lands, kills Dana. Dana
     * struck first in that life, and Bob in his second, whose exchange with her was still going: he is
     * not cleared, since he was not defending in every life he fought her in.
     */
    @Test
    @DisplayName("TNT lit two lives back kills Dana: Dana struck first in that life, but Bob opened in the next, so he is not cleared")
    void harmTwoLivesBackIsJudgedInItsOwnLife() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .melee(Players.BOB, Players.DANA)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .blastKillFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    /**
     * Dana opened on Bob and killed him, and his cloud killed her seventeen quiet seconds later,
     * under a window of five. Her blows on the Bob who came back are of his next life, so they are no
     * exchange of the life his cloud is of: that life ended at his death, and the cloud's blow after
     * the quiet starts an exchange of its own.
     */
    @Test
    @DisplayName("the deceased's blows on the next life are no exchange of the earlier one, which a lull ended")
    void theDeceasedsBlowsOnTheNextLifeDoNotBridgeTheEarlierLife() {
        AttributionRule fiveSeconds = new AttributionRule(5_000L, RULE.fairShareFraction(), true);
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .pause(6)
                .melee(Players.DANA, Players.BOB)
                .pause(3)
                .melee(Players.DANA, Players.BOB)
                .pause(3)
                .melee(Players.DANA, Players.BOB)
                .pause(1)
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, fiveSeconds)).isFalse();
    }

    @Test
    @DisplayName("a cloud spread two lives back kills Dana: Bob struck first in that life, so he was not defending")
    void harmTwoLivesBackOfTheOneWhoStruckFirstIsNoDefence() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .blastFor(Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("harm two lives back kills Dana, Bob's second life having no fight with her at all: his first life decides")
    void harmTwoLivesBackWithNothingBetweenThem() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .kill(Players.CARL, Players.BOB)
                .blastFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .blastKillFor(Players.BOB, Players.DANA, 1.0).leftBehind(2)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    @Test
    @DisplayName("Bob's burn did most of the harm and Carl landed the last blow: Bob was defending himself all the same, Carl was not")
    void aShareLeftBehindIsJudgedInItsLifeWhateverBlowKilled() {
        FightDto fight = Fights.fight()
                .meleeFor(Players.DANA, Players.BOB, 2.0)
                .meleeFor(Players.BOB, Players.DANA, 2.0)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 4.0).ofAnEarlierLife()
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 4.0).ofAnEarlierLife()
                .killFor(Players.CARL, Players.DANA, 1.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.DANA, RULE))
                .as("named for his share").contains(Players.BOB);
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.CARL, RULE)).isFalse();
    }

    @Test
    @DisplayName("Carl was told and stepped in while Bob lived; Bob's fire then kills Dana: both were defending")
    void aBystanderWhoSteppedInBeforeTheDefendedDiedIsStillADefender() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .told(Players.DANA, Players.BOB, Players.CARL)
                .melee(Players.BOB, Players.DANA)
                .melee(Players.CARL, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.CARL, RULE)).isTrue();
    }

    @Test
    @DisplayName("Carl stepped in only past the grace after Dana had killed Bob: Bob was defending himself, Carl defended nobody")
    void aBystanderWhoSteppedInAfterTheDefendedDiedIsNot() {
        FightDto fight = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .told(Players.DANA, Players.BOB, Players.CARL)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .pause(11)
                .melee(Players.CARL, Players.DANA)
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.CARL, RULE)).isFalse();
    }

    @Test
    @DisplayName("Dana's own fire from her earlier life on Bob is no opening of hers: she struck first again after it, and Bob was defending")
    void theDeceasedsHarmLeftBehindOpensNothing() {
        FightDto struckAgain = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .hazard(Players.DANA, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .build();
        FightDto bobFirst = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .hazard(Players.DANA, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.BOB, Players.DANA)
                .hazard(Players.DANA, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(struckAgain, Players.DANA, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(bobFirst, Players.DANA, RULE))
                .as("her old fire still burning in him is no blow of hers; he struck first in her new life").isFalse();
    }

    @Test
    @DisplayName("Bob's death not in the fight: his fire is of the life he lit it in, so the one who struck first in it decides")
    void aDeathTheFightDoesNotHold() {
        FightDto danaFirst = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .diedUnseen(Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();
        FightDto bobFirst = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .melee(Players.DANA, Players.BOB)
                .diedUnseen(Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(danaFirst, Players.DANA, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(bobFirst, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("Bob's wolf bit first, Bob died where the fight does not see, the wolf fought on: Bob back and killing Dana struck first")
    void aWolfFightingOnForADeadOwnerIsNoOpeningOfTheDeceased() {
        FightDto bobKills = Fights.fight()
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .diedUnseen(Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .kill(Players.BOB, Players.DANA)
                .build();
        FightDto wolfKills = Fights.fight()
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .diedUnseen(Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petKill(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(bobKills, Players.DANA, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(wolfKills, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("Bob and his wolf open on Dana, she kills Bob, the wolf fights on while he is dead, Bob back kills her: he struck first")
    void aWolfFightingOnWhileItsOwnerIsDeadCoversNothing() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    // ---- a pet struck while its owner is dead is struck for the life that ended ----

    @Test
    @DisplayName("Bob and his wolf opened on Dana; she struck the wolf while Bob was dead; Bob back kills her: he struck first")
    void aPetStruckWhileItsOwnerIsDeadOpensNothingWhenTheyComeBack() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    @Test
    @DisplayName("Dana opened on Bob and killed him; his wolf fought on; Bob back kills her at once: one exchange she opened")
    void aWolfFightingOnCarriesTheExchangeIntoItsOwnersNextLife() {
        FightDto atOnce = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.BOB, Players.DANA)
                .build();
        FightDto afterALull = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .pause(40)
                .melee(Players.BOB, Players.DANA)
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(atOnce, Players.DANA, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(afterALull, Players.DANA, RULE))
                .as("a lull longer than the window, and in his new life he struck first").isFalse();
    }

    /**
     * Bob comes back and does nothing, and his wolf, fighting on, kills Dana. The wolf never left the
     * fight, so its fight carries Bob's life that ended on into the next: one exchange, which Dana
     * opened, whichever blow came first once he was back.
     */
    @Test
    @DisplayName("the wolf kills Dana once Bob is back: its fight never stopped, so the exchange is the one Dana opened")
    void aWolfKillingOnceItsOwnerIsBackIsJudgedInTheirNewLife() {
        FightDto struckOnlyWhileHeWasDead = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .petKill(REX, Players.BOB, Players.DANA, 1.0)
                .build();
        FightDto struckOnceHeWasBack = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .hitOnPet(Players.DANA, REX, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0)
                .petKill(REX, Players.BOB, Players.DANA, 1.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(struckOnlyWhileHeWasDead, Players.DANA, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(struckOnceHeWasBack, Players.DANA, RULE)).isTrue();
    }

    /**
     * Carl killed Bob, with no fight between Bob and Dana. While Bob was dead Dana struck his wolf,
     * and the wolf, fighting for the life that ended, killed her. That life is judged, and her blow
     * on the wolf is in it though it landed after his death: she struck first.
     */
    @Test
    @DisplayName("struck while Bob was dead, his wolf kills Dana before he is back: her blow on it opened that life's exchange")
    void aPetStruckWhileItsOwnerIsDeadIsReadInTheLifeThatEnded() {
        FightDto fight = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .petKill(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isTrue();
    }

    /**
     * Bob opened on Dana, died, and his cloud, spread before, killed her after she struck his wolf.
     * The life his cloud is of is the one he opened, and her blow on the wolf while he was dead, read
     * in that life, comes after his opening: he was not defending.
     */
    @Test
    @DisplayName("a cloud Bob left behind kills Dana after she struck his wolf while he was dead: the life he opened decides")
    void harmLeftBehindAndAPetStruckWhileItsOwnerIsDeadAreOneLife() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.DANA)
                .kill(Players.DANA, Players.BOB)
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    /**
     * Carl killed Bob and then Dana. Bob, back, struck Dana's wolf while she was dead, and Dana, back,
     * struck Bob; then a cloud Bob had spread before he died killed her. A blow on her wolf while she
     * was dead is on the life she had before, so it is no harm on the life she died in. His only harm
     * on that life is the cloud, which is judged in the life it was spread in: there it was his
     * opening, so he was not defending.
     */
    @Test
    @DisplayName("a blow on the deceased's wolf while she was dead is no harm on her present life: it does not decide which life of the killer is judged")
    void aBlowOnTheDeceasedsPetWhileSheWasDeadIsNoHarmOnHerPresentLife() {
        FightDto fight = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .kill(Players.CARL, Players.DANA)
                .hitOnPet(Players.BOB, REX, Players.DANA).whileItsOwnerIsDead()
                .melee(Players.DANA, Players.BOB)
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.DANA, RULE)).isFalse();
    }

    /**
     * Carl killed Dana, and Bob struck her wolf while she was dead. Dana, back, went for Bob; Carl
     * killed Bob; and a cloud Bob had spread killed Dana. Her wolf's fight with Bob carried on into
     * the life she came back to, so the two lives of hers are one exchange with him, and he opened
     * it on her wolf. After a lull longer than the window her going for him opens an exchange of its
     * own, in which she struck first.
     */
    @Test
    @DisplayName("the killer struck the deceased's wolf while she was dead and she came back at once: he opened on her side")
    void aBlowOnTheDeceasedsPetCarriesIntoTheLifeSheCameBackTo() {
        FightDto atOnce = Fights.fight()
                .melee(Players.CARL, Players.DANA)
                .kill(Players.CARL, Players.DANA)
                .hitOnPet(Players.BOB, REX, Players.DANA).whileItsOwnerIsDead()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();
        FightDto afterALull = Fights.fight()
                .melee(Players.CARL, Players.DANA)
                .kill(Players.CARL, Players.DANA)
                .hitOnPet(Players.BOB, REX, Players.DANA).whileItsOwnerIsDead()
                .pause(40)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .cloudKillFor(Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(atOnce, Players.DANA, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(afterALull, Players.DANA, RULE)).isTrue();
    }

    /** Blame is unchanged: killing a dog that bit first is defence, whether or not its owner was dead. */
    @Test
    @DisplayName("the wolf itself killed while Bob is dead is judged by its own blows: it bit first, so killing it was defence")
    void aPetKilledWhileItsOwnerIsDeadIsJudgedByItsOwnBlows() {
        FightDto bitFirst = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petKilled(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .build();
        FightDto struckFirst = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .hitOnPet(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .petBite(REX, Players.BOB, Players.DANA, 1.0).ofAnEarlierLife()
                .petKilled(Players.DANA, REX, Players.BOB).whileItsOwnerIsDead()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(bitFirst, REX, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(struckFirst, REX, RULE)).isFalse();
    }

    @Test
    @DisplayName("a bystander who struck Bob's wolf while Bob was dead is in no exchange with the Bob who came back: they may step in for him")
    void mayStepInIgnoresAPetStruckWhileItsOwnerWasDead() {
        FightDto opening = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .hitOnPet(Players.CARL, REX, Players.BOB).whileItsOwnerIsDead()
                .melee(Players.DANA, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.DANA, Players.BOB, Players.CARL, RULE)).isTrue();
    }

    @Test
    @DisplayName("somebody's fire from a life that ended starts no fight a bystander is told about: they may step in as anybody may")
    void mayStepInIgnoresHarmLeftBehind() {
        FightDto opening = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .melee(Players.CARL, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.mayStepIn(opening, Players.CARL, Players.DANA, Players.ALICE, RULE)).isTrue();
    }

    // ---- the third review's probes: lives are numbers on the hits, and nothing is counted from the list ----

    /**
     * P1. Alice opens on Bob, he answers, and a zombie kills him. Back, Bob strikes Alice first and
     * sets her alight, and Alice kills him; his fire then kills her. A fight that lost the zombie's
     * kill - the prune once dropped it at his second death - merged his two lives when they were
     * counted from the deaths in the list, and cleared him. The lives are stored on the hits, so the
     * fight as production holds it, the whole list, and the list without that kill all agree: he
     * opened on her in his second life, and is not cleared.
     */
    @Test
    @DisplayName("P1: without an earlier death of the killer in the fight, his lives stay apart: he opened on her in the second")
    void p1ThePruneCannotMergeTwoLives() {
        List<AttackDto> hits = List.copyOf(Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .mobKillFor(Players.BOB, "ZOMBIE", 20.0)
                .pause(4)
                .melee(Players.BOB, Players.ALICE)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .kill(Players.ALICE, Players.BOB)
                .pause(7)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build().attacks());
        FightDtoImp whole = Fights.fight().build();
        hits.forEach(whole::addAttack);
        FightDtoImp asProductionHoldsIt = Fights.fight().build();
        hits.subList(0, 3).forEach(asProductionHoldsIt::addAttack);
        asProductionHoldsIt = asProductionHoldsIt.goneOnAfterADeathThatOpensNoCase(Players.BOB);
        hits.subList(3, 6).forEach(asProductionHoldsIt::addAttack);
        asProductionHoldsIt = asProductionHoldsIt.goneOnAfterADeathThatOpensNoCase(Players.BOB);
        hits.subList(6, hits.size()).forEach(asProductionHoldsIt::addAttack);

        FightDtoImp withoutTheZombiesKill = Fights.fight().build();
        hits.stream().filter(hit -> hit != hits.get(2)).forEach(withoutTheZombiesKill::addAttack);

        Assertions.assertThat(SelfDefenceResolver.wasDefending(asProductionHoldsIt, Players.ALICE, Players.BOB, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(whole, Players.ALICE, Players.BOB, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(withoutTheZombiesKill, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    /** P2: harm of a life that ended does not hide behind a blow of the next: every life is judged. */
    @Test
    @DisplayName("P2: aggressor in the life that ended, defender in the next: not cleared")
    void p2AnAggressorInTheLifeThatEndedIsNotCleared() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .pause(2)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("P2: defender in both lives: cleared")
    void p2ADefenderInBothLivesIsCleared() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .kill(Players.ALICE, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .pause(2)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .hazardKill(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("P2: defender in the life that ended, aggressor in the next: not cleared")
    void p2AnAggressorInTheNextLifeIsNotCleared() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .kill(Players.ALICE, Players.BOB)
                .pause(2)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isFalse();
    }

    /**
     * P3. Alice opens on Bob and kills him, and on the same tick a blow of his, answering hers,
     * kills her. The recorder writes that blow after his death on the tick, as of the life that ended
     * ({@code PlayerLives.lifeBegun}): he was defending. Read by its place after his death, it was his
     * next life striking first.
     */
    @Test
    @DisplayName("P3: a blow written after its dealer's death on the same tick is of the life that ended: he was defending")
    void p3ABlowAfterADeathOnItsTickIsOfTheLifeThatEnded() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isTrue();
    }

    /**
     * P4. Alice opens on Bob and kills him. Back, Bob fires on Alice unprovoked, dies of his own TNT
     * - a death written nowhere - and his arrow kills her. The arrow is of the life he fired it in,
     * whatever deaths the fight holds: he opened on her in it, and is not cleared.
     */
    @Test
    @DisplayName("P4: a death the fight does not hold between the shot and its landing still leaves the shot in its own life")
    void p4AnUnseenDeathLeavesTheShotInItsOwnLife() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .pause(5)
                .diedUnseen(Players.BOB)
                .shotKill(Players.BOB, Players.ALICE).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isFalse();
    }

    /**
     * P5. Bob opened on Alice in his first life, she killed him; in his second she opened on him and
     * Carl killed him. Burns from both lives land on her, and Carl finishes her. Bob was the
     * aggressor in one of the lives he harmed her in, so he is not cleared, though the most recent
     * of his harm is of the life he defended.
     */
    @Test
    @DisplayName("P5: two lives of Bob harm Alice, and Carl finishes her: Bob opened in one, so he is not cleared")
    void p5EveryLifeThatHarmedHerIsJudged() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .kill(Players.ALICE, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0)
                .kill(Players.CARL, Players.BOB)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 6.0).leftBehind(2)
                .hazard(Players.BOB, Players.ALICE, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .killFor(Players.CARL, Players.ALICE, 1.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
    }

    /** P7. A wolf whose owner dies and comes back is judged on its own blows when it is killed. */
    @Test
    @DisplayName("P7: Bob's wolf bites Alice first, Carl kills Bob, the wolf bites on, Alice kills it: she was defending")
    void p7APetKilledIsJudgedOnItsOwnBlows() {
        FightDto fight = Fights.fight()
                .petBite(REX, Players.BOB, Players.ALICE, 2.0)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .petBite(REX, Players.BOB, Players.ALICE, 2.0).ofAnEarlierLife()
                .petKilled(Players.ALICE, REX, Players.BOB).whileItsOwnerIsDead()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, REX, RULE)).isTrue();
    }

    // ---- a pet does not die with its owner: its fight carries the owner's lives on into one ----

    /**
     * Bob attacks Alice's wolf and it fights back; Alice dies somewhere else and comes back; the wolf
     * fights on and kills Bob. Its fight never stopped, so Alice's two lives are one exchange with Bob,
     * which he opened: she is cleared whichever blow came first once she was back.
     */
    @Test
    @DisplayName("a pet's fight goes on through its owner's death: the one who opened it is the aggressor, whatever lands first after")
    void aPetsFightIsOneExchangeThroughItsOwnersDeath() {
        FightDto wolfFirstAfter = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petKill(REX, Players.ALICE, Players.BOB, 2.0)
                .build();
        FightDto bobFirstAfter = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .petKill(REX, Players.ALICE, Players.BOB, 2.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(wolfFirstAfter, Players.BOB, Players.ALICE, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(bobFirstAfter, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    @Test
    @DisplayName("a wolf at its owner's side opens on Bob, its owner dies, it fights on, she comes back: she is not cleared, in either order")
    void aPetThatOpenedCarriesTheOpeningThroughItsOwnersDeath() {
        FightDto wolfFirstAfter = Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petKill(REX, Players.ALICE, Players.BOB, 2.0)
                .build();
        FightDto bobFirstAfter = Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .petKill(REX, Players.ALICE, Players.BOB, 2.0)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(wolfFirstAfter, Players.BOB, Players.ALICE, RULE)).isFalse();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(bobFirstAfter, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    @Test
    @DisplayName("Bob attacks Alice's dog, she dies elsewhere, comes back and at once kills Bob while the dog's fight goes on: cleared")
    void anOwnerBackIntoTheirDogsFightIsDefending() {
        FightDto atOnce = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();
        FightDto afterALull = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .pause(40)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(atOnce, Players.BOB, RULE)).as("Bob opened on her side").isTrue();
        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(afterALull, Players.BOB, RULE))
                .as("after a lull longer than the window her swing is an exchange of its own").isFalse();
    }

    /**
     * The window decides the join, not only the walk: Bob strikes Alice's wolf; her arrow, loosed in
     * the life that ends, lands on him twenty seconds later; twenty more, and Alice, back, goes for
     * him and kills him. Forty seconds lie between the wolf's last blow and her return, more than the
     * window, so her two lives are not joined: in the one she came back to she struck first.
     */
    @Test
    @DisplayName("a wolf's fight carries an owner's life on only within the window of their return: an arrow between does not stretch it")
    void aPetsFightJoinsTwoLivesOnlyWithinTheWindow() {
        FightDto fight = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .diedUnseen(Players.ALICE)
                .pause(19)
                .shot(Players.ALICE, Players.BOB).ofAnEarlierLife()
                .pause(19)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isFalse();
    }

    /** The mirror on the deceased's side: her wolf's fight carries her earlier life into the one she died in. */
    @Test
    @DisplayName("Bob strikes Dana's wolf, she dies elsewhere and comes back at once at him, and he kills her: he opened on her side")
    void theDeceasedsPetCarriesHerEarlierLifeIntoTheOneSheDiedIn() {
        FightDto fight = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.DANA)
                .petBite(REX, Players.DANA, Players.BOB, 1.0)
                .diedUnseen(Players.DANA)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.BOB, Players.DANA)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.DANA, Players.BOB, RULE)).isFalse();
    }

    /** And in stepping in: the defended's wolf carries their life on, and the notice told of it with it. */
    @Test
    @DisplayName("Alice is told as Bob attacks Carl's wolf; a zombie kills Carl and he is back at once; Alice steps in: she defended him")
    void aNoticeCoversTheLifeTheDefendedsPetCarriedOnInto() {
        FightDto fight = Fights.fight()
                .hitOnPet(Players.BOB, REX, Players.CARL)
                .told(Players.BOB, Players.CARL, Players.ALICE)
                .petBite(REX, Players.CARL, Players.BOB, 1.0)
                .mobKillFor(Players.CARL, "ZOMBIE", 20.0)
                .hitOnPet(Players.BOB, REX, Players.CARL)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    /**
     * P2 of the fourth review. Bob opens on Alice; her Fire Aspect blow sets him alight; he kills her
     * on that tick; the burn kills him. A dead player lights nothing, so the burn is of the life he
     * ended: she was defending, and the burn is hers to answer for in that life.
     */
    @Test
    @DisplayName("a burn lit on the tick its lighter was killed is of the life that ended: she was defending")
    void aBurnLitOnTheTickItsLighterDiedIsOfTheLifeThatEnded() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .hazard(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.BOB, RULE)).isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    /**
     * P6 of the fifth review. Bob opens on Alice, she shoots him, he kills her, and her second arrow,
     * loosed before, knocks him off a ledge to his death. The fall is of the life the arrow is of: she
     * was defending in her one life, and is cleared.
     */
    @Test
    @DisplayName("P6: a fall Alice's arrow sent Bob on after she died is of the life she loosed it in: she was defending")
    void p6AFallAfterARangedKnockIsOfTheKnocksLife() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .shot(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .shot(Players.ALICE, Players.BOB).ofAnEarlierLife()
                .pause(1)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0).ofAnEarlierLife()
                .build();

        Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.BOB, RULE)).isTrue();
    }

    /**
     * Alice punches Bob; then, in a duel, his wolf bites her and she kills him. Bob, back, goes for her
     * at once, and she kills him. The bite was lawful, so it carried no fight of his wolf's on: in the
     * life he came back to he struck first, and she was defending.
     */
    @Test
    @DisplayName("a lawful bite carries no wolf's fight on into its owner's next life: it bridges no lull")
    void aLawfulBiteBridgesNothing() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .lawfulPetBite(REX, Players.BOB, Players.ALICE, 2.0)
                .lawfulKillFor(Players.ALICE, Players.BOB, 20.0)
                .pause(3)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).isTrue();
    }

    /**
     * Bob's wolf bites Alice; Carl kills Bob. Ten minutes later Alice goes for Bob, he hits back, and
     * she kills him. A window of zero is any lull: his wolf's fight carried his first life on into the
     * one he came back to, and the wolf opened it. Under the shipped window the two are apart.
     */
    @Test
    @DisplayName("a window of zero joins a wolf's fight to its owner's next life across any lull")
    void aWindowOfZeroJoinsAcrossAnyLull() {
        FightDto fight = Fights.fight()
                .petBite(REX, Players.BOB, Players.ALICE, 2.0)
                .kill(Players.CARL, Players.BOB)
                .pause(600)
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE,
                new AttributionRule(0L, RULE.fairShareFraction(), true))).as("window zero").isTrue();
        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.BOB, Players.ALICE, RULE)).as("shipped window").isFalse();
    }

    /**
     * Alice's wolf bites Bob, and he strikes it; Carl kills Alice, her wolf bites on, and she dies
     * again where the fight does not see before anything of her second life is written. In her third,
     * Bob goes for her, she hits back, and he kills her. Her second life had no hit with Bob, so the
     * wolf's fight carried her first life on into her third, and her wolf opened it: Bob was defending.
     */
    @Test
    @DisplayName("a wolf's fight carries its owner on past a life with no hit between the two: the next life with one")
    void aWolfsFightPassesOverALifeWithNoHit() {
        FightDto fight = Fights.fight()
                .petBite(REX, Players.ALICE, Players.BOB, 2.0)
                .hitOnPet(Players.BOB, REX, Players.ALICE)
                .kill(Players.CARL, Players.ALICE)
                .petBite(REX, Players.ALICE, Players.BOB, 2.0).ofAnEarlierLife()
                .diedUnseen(Players.ALICE)
                .pause(3)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.BOB, Players.ALICE)
                .build();

        Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
    }

    // ---- with no earlier death, a fight is judged the same whether its lives were recorded or not ----

    @Test
    @DisplayName("over some 14,500 random fights with no earlier death, recorded and not recorded give the same verdicts")
    void withNoEarlierDeathLivesChangeNothing() {
        UUID[] players = {Players.ALICE, Players.BOB, Players.CARL, Players.DANA};
        int compared = 0;
        for (int seed = 0; seed < 20_000; seed++) {
            compared += sameVerdicts(seed, players);
        }
        Assertions.assertThat(compared).as("fights compared").isGreaterThan(14_000);
    }

    /** One random fight, built twice from one seed: returns 1 when compared, and fails on a difference. */
    private static int sameVerdicts(int seed, UUID[] players) {
        Optional<List<FightDto>> recorded = randomFight(new Random(seed), players, Fights.fight());
        Optional<List<FightDto>> notRecorded = randomFight(new Random(seed), players, Fights.fight().livesNotRecorded());
        if (recorded.isEmpty() || notRecorded.isEmpty()) {
            return 0;
        }
        for (boolean defendOthers : new boolean[] {false, true}) {
            AttributionRule rule = new AttributionRule(30_000L, 0.8D, defendOthers);
            Assertions.assertThat(verdicts(recorded.get(), players, rule))
                    .as("seed %s", seed).isEqualTo(verdicts(notRecorded.get(), players, rule));
        }
        return 1;
    }

    /**
     * What the killing's verdicts are. Who is told is left out: in a fight recorded with lives telling
     * is the judgement asked in advance, and one stored before lives keeps the telling it always had,
     * so the two differ by design (the fences hold the telling to the judgement).
     */
    private static List<Boolean> verdicts(List<FightDto> beforeAndAfter, UUID[] players, AttributionRule rule) {
        FightDto killed = beforeAndAfter.get(1);
        UUID deceased = killed.attacks().stream().filter(AttackDto::wasLethal).findFirst().orElseThrow().victimUniqueIdentifier();
        List<Boolean> verdicts = new ArrayList<>();
        verdicts.add(SelfDefenceResolver.isSelfDefence(killed, deceased, rule));
        Arrays.stream(players).forEach(player -> verdicts.add(SelfDefenceResolver.wasDefending(killed, deceased, player, rule)));
        return verdicts;
    }

    /** Melee, misses, lulls, notices and lawful hits between four players, then one killing; no earlier death. */
    private static Optional<List<FightDto>> randomFight(Random random, UUID[] players, Fights fight) {
        int length = 2 + random.nextInt(10);
        IntStream.range(0, length).forEach(step -> randomStep(random, players, fight));
        UUID deceased = players[random.nextInt(players.length)];
        UUID killer = players[random.nextInt(players.length)];
        if (deceased.equals(killer)) {
            return Optional.empty();
        }
        FightDto opening = fight.build();
        if (opening.attacks().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(List.of(opening, fight.kill(killer, deceased).build()));
    }

    private static void randomStep(Random random, UUID[] players, Fights fight) {
        UUID attacker = players[random.nextInt(players.length)];
        UUID victim = players[random.nextInt(players.length)];
        if (attacker.equals(victim)) {
            return;
        }
        switch (random.nextInt(9)) {
            case 0, 1, 2, 3, 4 -> fight.melee(attacker, victim);
            case 5 -> fight.miss(attacker, victim);
            case 6 -> fight.pause(5 + random.nextInt(40));
            case 7 -> fight.told(attacker, victim, players[random.nextInt(players.length)]);
            default -> fight.lawfulHitFor(attacker, victim, 1.0);
        }
    }
}
