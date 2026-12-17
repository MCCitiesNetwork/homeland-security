package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;


import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Regression net for "Stop blaming bystanders for murders they were nowhere near".
 * <p>
 * Every attacker anywhere in a fight used to become a suspect. Real players got criminal records,
 * wanted levels and jail sentences out of it, and the cleanup had to be run by hand against the live
 * database. The rules below are pure functions of the recorded hits, so none of this needed a server
 * to reproduce - only a test.
 */
class CaseAttributionTest {

    /** What the shipped config says, read from the one place it is written. */
    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    private static final UUID WOLF = UUID.nameUUIDFromBytes("a-wolf".getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("Thorns names nobody: the attacker who pricked themselves on it is not a murder")
    void thornsAloneNamesNobody() {
        // The report: ALICE attacked BOB, who had consented, and his Thorns killed her.
        Fights recorded = Fights.fight()
                .consentHitFor(Players.ALICE, Players.BOB, 2.0D)
                .thornsFor(Players.BOB, Players.ALICE, 2.0D)
                .thornsFor(Players.BOB, Players.ALICE, 2.0D);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto fight = recorded.build();
        KillingBlows.stamp(fight, Players.ALICE, AttributionRule.DEFAULT, diedAt);

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.ALICE, AttributionRule.DEFAULT)).isEmpty();
    }

    @Test
    @DisplayName("Thorns finishing somebody another player beat down names that player")
    void thornsFinishingABeatingNamesTheBeater() {
        Fights recorded = Fights.fight()
                .meleeFor(Players.CARL, Players.ALICE, 16.0D)
                .melee(Players.ALICE, Players.BOB)
                .thornsFor(Players.BOB, Players.ALICE, 3.0D);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto fight = recorded.build();
        KillingBlows.stamp(fight, Players.ALICE, AttributionRule.DEFAULT, diedAt);

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.ALICE, AttributionRule.DEFAULT))
                .containsExactly(Players.CARL);
    }

    @Test
    @DisplayName("a bystander in the same brawl is not a suspect")
    void bystanderInTheSameBrawlIsNotASuspect() {
        // ALICE kills BOB. CARL and DANA trade blows in the same fight, having touched neither.
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .melee(Players.DANA, Players.CARL)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("only the person who actually struck BOB is a suspect")
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("an arrow that missed does not make you a suspect")
    void aMissOnTheVictimIsNotEnough() {
        // A projectile is recorded against whoever it landed near so the arrow can become evidence.
        // An arrow at the scene is not a killing.
        FightDto brawl = Fights.fight().kill(Players.ALICE, Players.BOB).miss(Players.CARL, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .containsExactly(Players.ALICE);
    }

    @Test
    void theVictimIsNeverTheirOwnPerpetrator() {
        FightDto brawl = Fights.fight().melee(Players.BOB, Players.ALICE).kill(Players.ALICE, Players.BOB).melee(Players.BOB, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("hits from before their last death are not part of this one: a duel, then a murder by somebody else")
    void hitsFromAnEarlierLifeAreNotCounted() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 10.0D).killFor(Players.ALICE, Players.BOB, 10.0D)
                .killFor(Players.CARL, Players.BOB, 10.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("Alice killed Bob in a duel; Carl killed him after he came back")
                .containsExactly(Players.CARL);
        Assertions.assertThat(CaseAttribution.attacksOnVictim(brawl, Players.BOB, RULE)).hasSize(1);
    }

    @Test
    @DisplayName("beaten to the last heart and finished by a zombie: the player who did the damage is named")
    void aCreaturesLastBlowDoesNotExcuseThePlayerWhoDidTheDamage() {
        FightDto brawl = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 19.0D).mobKillFor(Players.BOB, "ZOMBIE", 1.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("tapped, then a fall nobody sent them on: the fall did the damage, and nobody is named")
    void aTapBeforeAFallOfTheirOwnNamesNobody() {
        FightDto brawl = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 1.0D).fallKill(Players.BOB, 19.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("two players did half each and a zombie finished it: both are named")
    void twoWhoDidTheDamageAreBothNamedWhenACreatureFinishes() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 9.5D).meleeFor(Players.CARL, Players.BOB, 9.5D)
                .mobKillFor(Players.BOB, "ZOMBIE", 1.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("a zombie did nearly all of it and a player landed the last blow: the killer is always named")
    void theKillerIsNamedHoweverMuchTheWorldDid() {
        FightDto brawl = Fights.fight().mobHitFor(Players.BOB, "ZOMBIE", 18.0D).killFor(Players.ALICE, Players.BOB, 2.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("what the world did counts in the split: a few hits beside a zombie's mauling are no share")
    void theWorldIsADealerInTheSplit() {
        // Split between the two players alone, CARL did half and was charged.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 5.0D).mobHitFor(Players.BOB, "ZOMBIE", 30.0D)
                .killFor(Players.ALICE, Players.BOB, 5.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("a wolf's kill is its owner's: the case names the player, not the pet")
    void aPetsKillNamesItsOwner() {
        FightDto mauling = Fights.fight().petBite(WOLF, Players.ALICE, Players.BOB, 6.0D).petKill(WOLF, Players.ALICE, Players.BOB, 6.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(mauling, Players.BOB, RULE)).containsExactly(Players.ALICE);
        Assertions.assertThat(CaseAttribution.caseParticipantIds(mauling, Players.BOB))
                .as("the pet was there, and so was the owner the case names")
                .contains(WOLF, Players.ALICE);
    }

    @Test
    @DisplayName("an owner and their wolf are one dealer: what the wolf did adds to what they did")
    void anOwnerAndTheirPetAreOneDealer() {
        // Counted apart, ALICE's two and her wolf's five were each under the bar beside CARL's ten.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 2.0D).petBite(WOLF, Players.ALICE, Players.BOB, 5.0D)
                .killFor(Players.CARL, Players.BOB, 10.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("an owner mauled by their own wolf was not killed by themselves, and nobody is named")
    void anOwnerKilledByTheirOwnPetNamesNobody() {
        FightDto turned = Fights.fight().petBite(WOLF, Players.BOB, Players.BOB, 6.0D).petKill(WOLF, Players.BOB, Players.BOB, 6.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(turned, Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("a fight that holds no blow that killed them names nobody, however much was dealt")
    void noKillingBlowNamesNobody() {
        FightDto beating = Fights.fight().meleeFor(Players.ALICE, Players.BOB, 19.0D).meleeFor(Players.CARL, Players.BOB, 1.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(beating, Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("a blow nobody answers for names nobody, though it names an attacker: it does not fall back to them")
    void aBlowToldNobodyAnswersNamesNobody() {
        FightDto told = Fights.fight().killNobodyAnswersFor(Players.ALICE, Players.BOB, 6.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(told, Players.BOB, RULE)).isEmpty();
        Assertions.assertThat(CaseAttribution.answerableFor(told.attacks().iterator().next())).isEmpty();
    }

    @Test
    @DisplayName("who answers for a hit in blame: the player, nobody for a lawful hit, nobody for a creature")
    void answerableForIsEmptyForALawfulHitAndACreature() {
        FightDto fight = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 2.0D)
                .lawfulHitFor(Players.CARL, Players.BOB, 2.0D)
                .mobHitFor(Players.BOB, "ZOMBIE", 2.0D)
                .build();
        List<AttackDto> attacks = List.copyOf(fight.attacks());

        Assertions.assertThat(CaseAttribution.answerableFor(attacks.get(0))).contains(Players.ALICE);
        Assertions.assertThat(CaseAttribution.answerableFor(attacks.get(1))).as("lawful").isEmpty();
        Assertions.assertThat(attacks.get(1).answeringAttacker()).as("though somebody answers for it").contains(Players.CARL);
        Assertions.assertThat(CaseAttribution.answerableFor(attacks.get(2))).as("a creature").isEmpty();
    }

    @Test
    @DisplayName("a pet's hit recorded before its owner was kept still names the pet, as it always did")
    void aPetWithNoOwnerOnRecordIsNamedItself() {
        FightDto old = Fights.fight().meleeFor(WOLF, Players.BOB, 6.0D).killFor(WOLF, Players.BOB, 6.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(old, Players.BOB, RULE)).containsExactly(WOLF);
    }

    @Test
    @DisplayName("killed in a duel, then by something that fired no damage event: the duel's hits are not this death's")
    void aDeathWithItsOwnBlowDoesNotReachBackPastTheLastOne() {
        // The second blow is the one the death writes for itself when nothing was recorded for it.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 10.0D)
                .killFor(Players.ALICE, Players.BOB, 10.0D)
                .fallKill(Players.BOB, 0.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("the case file holds the deceased's wolf's bites, as it holds the deceased's own blows")
    void theCaseFileHoldsTheDeceasedsPetsBlows() {
        // Blame and self-defence read the wolf's bites as BOB's. Left out of the file, the detective
        // was shown a killing with half of what led to it missing.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .petBite(WOLF, Players.BOB, Players.ALICE, 4.0D)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB)).hasSize(3);
    }

    @Test
    @DisplayName("an outsider kills a duellist: the duel partner's hits are on record, and nobody's to answer for")
    void aDuelPartnersHitsAreNotCharged() {
        // ALICE and BOB are duelling; CARL joins in and kills BOB. Counted as hers, ALICE's duel hits
        // were a fair share, and she was named for a killing she had agreed to fight fairly.
        FightDto brawl = Fights.fight().lawfulHitFor(Players.ALICE, Players.BOB, 10.0D).killFor(Players.CARL, Players.BOB, 10.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.CARL);
        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB)).as("still in the case file").hasSize(2);
    }

    @Test
    @DisplayName("a lawful hit counts in the split as the world's does: a tap beside a duel's damage is no share")
    void lawfulDamageIsTheWorldsInTheSplit() {
        FightDto brawl = Fights.fight()
                .lawfulHitFor(Players.ALICE, Players.BOB, 30.0D).meleeFor(Players.DANA, Players.BOB, 5.0D)
                .killFor(Players.CARL, Players.BOB, 5.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.CARL);
    }

    @Test
    @DisplayName("a hit before the duel began is charged, though the duel's hits are not")
    void hitsOutsideTheDuelAreStillCharged() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 10.0D).lawfulHitFor(Players.ALICE, Players.BOB, 10.0D)
                .killFor(Players.CARL, Players.BOB, 10.0D)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("killed by TNT somebody lit: the case names the lighter")
    void aBlastNamesItsLighter() {
        FightDto blast = Fights.fight().blastKillFor(Players.ALICE, Players.BOB, 20.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(blast, Players.BOB, RULE)).containsExactly(Players.ALICE);
        Assertions.assertThat(CaseAttribution.caseParticipantIds(blast, Players.BOB)).contains(Players.ALICE, Players.BOB);
    }

    @Test
    @DisplayName("TNT nobody lit - a trap the victim set off - names nobody")
    void aBlastNobodyLitNamesNobody() {
        FightDto trap = Fights.fight().mobKillFor(Players.BOB, "TNT", 20.0D).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(trap, Players.BOB, RULE)).isEmpty();
    }

    @Test
    void aMobKillNamesNobody() {
        FightDto brawl = Fights.fight().mobKill(Players.BOB, "ZOMBIE").build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).isEmpty();
    }

    @Test
    void anEmptyFightNamesNobody() {
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(Fights.fight().build(), Players.BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("suspects are listed in first-strike order")
    void suspectsAreInFirstStrikeOrder() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 5.0)
                .meleeFor(Players.ALICE, Players.BOB, 10.0)
                .killFor(Players.CARL, Players.BOB, 5.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("a LinkedHashSet keeps the order a detective first sees them in")
                .containsExactly(Players.CARL, Players.ALICE);
    }

    @Test
    void anAttackerWhoStruckTwiceAppearsOnce() {
        FightDto brawl = Fights.fight().melee(Players.ALICE, Players.BOB).melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    void attacksOnVictimKeepsOnlyLandedHitsOnThatPerson() {
        FightDto brawl = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .miss(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(CaseAttribution.attacksOnVictim(brawl, Players.BOB, RULE))
                .as("two landed hits on BOB; the miss and the hit on DANA are not this case")
                .hasSize(2)
                .allSatisfy(attack -> {
                    Assertions.assertThat(attack.victimUniqueIdentifier()).isEqualTo(Players.BOB);
                    Assertions.assertThat(attack.wasHit()).isTrue();
                });
    }

    @Test
    @DisplayName("attacksInvolving reads the exchange both ways")
    void attacksInvolvingIncludesWhatTheDeceasedDidBack() {
        // A detective tells a murder from a fight somebody lost by what the deceased did back.
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .build();

        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB))
                .as("BOB's hit on ALICE counts; CARL hitting DANA is another quarrel entirely")
                .hasSize(2);
    }

    @Test
    void attacksInvolvingIncludesAMobHitOnTheDeceased() {
        FightDto brawl = Fights.fight().mobHit(Players.BOB, "SKELETON").melee(Players.CARL, Players.DANA).build();

        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB)).hasSize(1);
    }

    @Test
    void attacksInvolvingExcludesAnExchangeBetweenTwoThirdParties() {
        FightDto brawl = Fights.fight().melee(Players.CARL, Players.DANA).melee(Players.DANA, Players.CARL).build();

        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB)).isEmpty();
    }

    @Test
    @DisplayName("case participants are the parties to this death, not everyone in the fight")
    void caseParticipantsExcludeBystanders() {
        FightDto brawl = Fights.fight()
                .melee(Players.BOB, Players.ALICE)
                .kill(Players.ALICE, Players.BOB)
                .melee(Players.CARL, Players.DANA)
                .build();

        Assertions.assertThat(CaseAttribution.caseParticipantIds(brawl, Players.BOB))
                .as("the fight touched four people; this death involved two")
                .containsExactlyInAnyOrder(Players.ALICE, Players.BOB);
    }

    @Test
    void caseParticipantsIncludeTheDeceased() {
        FightDto brawl = Fights.fight().kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.caseParticipantIds(brawl, Players.BOB)).contains(Players.BOB);
    }

    @Test
    @DisplayName("a miss still counts as participation, but not as blame")
    void aMissMakesYouAParticipantButNotASuspect() {
        // attacksInvolving does not filter on wasHit, so the arrow's owner is part of the case file
        // even though attacksOnVictim - and so blame - excludes them.
        FightDto brawl = Fights.fight().kill(Players.ALICE, Players.BOB).miss(Players.CARL, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.caseParticipantIds(brawl, Players.BOB)).contains(Players.CARL);
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).doesNotContain(Players.CARL);
    }

    @Test
    @DisplayName("a hit older than the window is not part of this death")
    void aHitFromBeforeTheWindowIsNotBlamed() {
        // CARL punches BOB and walks away. The brawl around BOB carries on, so the fight is still
        // alive an hour later - and it was a cactus that killed him, not CARL.
        FightDto brawl = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .pause(3600)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("an hour-old punch had nothing to do with how they died")
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("beaten to one heart and finished by a cactus: whoever did the damage is blamed")
    void beatenToOneHeartThenKilledBySomethingElseBlamesWhoDidTheDamage() {
        // Inside thirty seconds, so the window does not decide it. This named nobody once: the
        // rule ran only when a player dealt the killing blow, and a cactus was a way out of it.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 18.0)
                .mobKill(Players.BOB, "CACTUS")
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("the cactus did five of the twenty-three")
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("beaten to one heart and finished by a fall: the fall counts as the heart it took")
    void beatenToOneHeartThenAFallBlamesWhoDidTheDamage() {
        // The recorder writes a blow as the health it took (FightRecorder.taken): seventeen
        // dealt by Alice, then a fall of thirty onto somebody with one heart left is recorded as one.
        // This test holds the rule on hits written by hand; HazardRecordingTest.aBlowIsWrittenAsTheHealthItTook
        // holds that the recorder writes them so. Together they hold both halves.
        FightDto asRecorded = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 17.0)
                .mobKillFor(Players.BOB, "FALL", 1.0)
                .build();
        // Written as how hard it was, the fall swells the total and Alice's share falls under the bar.
        FightDto asDealt = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 17.0)
                .mobKillFor(Players.BOB, "FALL", 30.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(asRecorded, Players.BOB, RULE))
                .as("17 of the 18 hearts of harm were Alice's")
                .containsExactly(Players.ALICE);
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(asDealt, Players.BOB, RULE))
                .as("the uncapped fall is why the cap exists: 17 of 47 is under a fair share")
                .isEmpty();
    }

    @Test
    @DisplayName("a tap far under a fair share is not a murderer")
    void aTapIsNotAMurder() {
        // CVReaper and GPXL72 on TequilaSalad: 0.59 against 22.40, and both were charged the same.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 0.59)
                .killFor(Players.ALICE, Players.BOB, 22.40)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("2.6% of the damage is not the same act as the blow that killed him")
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("everyone in a mob killing is blamed, however many of them there are")
    void aFairShareScalesWithTheSizeOfTheMob() {
        // Eight people are an eighth each, so any fixed threshold excuses all of them. Measured
        // against an even split, an eighth is exactly a fair share.
        Fights brawl = Fights.fight();
        List<UUID> mob = new ArrayList<>();
        for (int member = 0; member < 8; member++) {
            UUID attacker = Players.named("mob-" + member);
            mob.add(attacker);
            brawl.meleeFor(attacker, Players.BOB, 2.5);
        }
        brawl.killFor(mob.get(0), Players.BOB, 2.5);

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl.build(), Players.BOB, RULE))
                .as("a mob killing is a mob killing")
                .containsExactlyInAnyOrderElementsOf(mob);
    }

    @Test
    @DisplayName("the killer is blamed even when somebody else did nearly all of it")
    void theKillerIsAlwaysBlamed() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.ALICE, Players.BOB, 19.0)
                .killFor(Players.CARL, Players.BOB, 1.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("landing the blow that killed them is never too small a part to answer for")
                .containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("somebody launched to their death names whoever launched them")
    void aFallSomebodyWasLaunchedIntoNamesTheLauncher() {
        // The bug report: a fishing rod does no damage, so the fall was the only hit and it had
        // nobody behind it. The case named no one and the kill went to whoever last punched BOB.
        FightDto launch = Fights.fight()
                .pull(Players.ALICE, Players.BOB)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(launch, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("a fall nobody caused still names nobody")
    void aFallNobodyCausedNamesNobody() {
        Fights recorded = Fights.fight().melee(Players.ALICE, Players.BOB).fall(Players.BOB, 18.0);
        TimestampDto diedAt = TimestampDto.of(recorded.nextTimestampMs());
        FightDto brawl = recorded.build();
        KillingBlows.stamp(brawl, Players.BOB, RULE, diedAt);

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("ALICE hit BOB, but the fall that killed him was his own")
                .isEmpty();
    }

    @Test
    @DisplayName("the damage of a fall belongs to whoever launched them, not to a tap on the way down")
    void hazardDamageCountsTowardTheLaunchersShare() {
        // ALICE launches BOB. CARL taps him in the air for one. The fall does eighteen. A share is
        // read off damage dealt or caused, so the fall is ALICE's: an even split is 9.5, the bar is
        // 7.6, and CARL's one is nowhere near it.
        FightDto launch = Fights.fight()
                .pull(Players.ALICE, Players.BOB)
                .meleeFor(Players.CARL, Players.BOB, 1.0)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 18.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(launch, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("somebody who did their share before the launch is still named beside the launcher")
    void aFairShareBesideTheLauncherIsStillNamed() {
        FightDto launch = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 12.0)
                .pull(Players.ALICE, Players.BOB)
                .hazardKill(Players.ALICE, Players.BOB, Hazard.FALL, 8.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(launch, Players.BOB, RULE))
                .containsExactlyInAnyOrder(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("pulling somebody with a rod is not a share of anything by itself")
    void aPullAloneNamesNobody() {
        // The pull is on record so that self-defence can see who started it. It dealt nothing, and
        // when CARL then kills BOB the fisher is no more a party to it than an archer who missed.
        FightDto brawl = Fights.fight().pull(Players.ALICE, Players.BOB).kill(Players.CARL, Players.BOB).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.CARL);
    }

    // ---- a fight that went on after the deceased died in it once already ----

    @Test
    @DisplayName("the case file of a second death starts after the first, both ways")
    void theCaseFileStartsAfterAnEarlierDeath() {
        // Carl and Bob trade blows and Carl kills him; the fight goes on. Alice kills the Bob who
        // came back. Neither what Carl did to Bob nor what Bob did to Carl is in this case.
        FightDto brawl = Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .melee(Players.BOB, Players.CARL)
                .kill(Players.CARL, Players.BOB)
                .melee(Players.BOB, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();
        List<AttackDto> all = List.copyOf(brawl.attacks());

        Assertions.assertThat(CaseAttribution.attacksInvolving(brawl, Players.BOB)).containsExactlyElementsOf(all.subList(3, 6));
        Assertions.assertThat(CaseAttribution.caseParticipantIds(brawl, Players.BOB)).containsExactlyInAnyOrder(Players.ALICE, Players.BOB);
        Assertions.assertThat(CaseAttribution.attacksOnVictim(brawl, Players.BOB, RULE)).containsExactlyElementsOf(all.subList(4, 6));
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("what somebody else did in the fight before the deceased's earlier death is not this case's either")
    void anEarlierDeathLeavesOutTheOthersToo() {
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 15.0)
                .kill(Players.DANA, Players.BOB)
                .meleeFor(Players.CARL, Players.BOB, 1.0)
                .killFor(Players.ALICE, Players.BOB, 9.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE))
                .as("Carl's fifteen were dealt to the Bob who died first; in this life Carl dealt one")
                .containsExactly(Players.ALICE);
        Assertions.assertThat(CaseAttribution.caseParticipantIds(brawl, Players.BOB))
                .containsExactlyInAnyOrder(Players.CARL, Players.ALICE, Players.BOB);
    }

    // ---- a burn weighed as its lighter's ----

    @Test
    @DisplayName("a burn somebody lit adds to their share: a blow and its burn beside the finisher's blows is a fair share")
    void aBurnAddsToItsLightersShare() {
        // The lighter's blow is 4, and six ticks of the burn are 6 more: 10. The finisher deals 12.
        // An even split is 11 and the bar 8.8, so the lighter is named, by the burn.
        Fights fight = Fights.fight().meleeFor(Players.CARL, Players.BOB, 4.0);
        for (int tick = 0; tick < 6; tick++) {
            fight.hazard(Players.CARL, Players.BOB, Hazard.FIRE, 1.0);
        }
        FightDto burned = fight.meleeFor(Players.ALICE, Players.BOB, 4.0).meleeFor(Players.ALICE, Players.BOB, 4.0)
                .killFor(Players.ALICE, Players.BOB, 4.0).build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(burned, Players.BOB, RULE))
                .containsExactlyInAnyOrder(Players.CARL, Players.ALICE);
    }

    @Test
    @DisplayName("a short burn beside the finisher's blows is no fair share")
    void aShortBurnIsNoShare() {
        // 4 and two ticks is 6 against the finisher's 12: an even split is 9 and the bar 7.2.
        FightDto burned = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 4.0)
                .hazard(Players.CARL, Players.BOB, Hazard.FIRE, 1.0)
                .hazard(Players.CARL, Players.BOB, Hazard.FIRE, 1.0)
                .meleeFor(Players.ALICE, Players.BOB, 4.0)
                .meleeFor(Players.ALICE, Players.BOB, 4.0)
                .killFor(Players.ALICE, Players.BOB, 4.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(burned, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("a hit older than the window before the victim's last hit is no share, however large")
    void theWindowIsMeasuredFromTheLastHit() {
        // 31 seconds is past the shipped 30, measured back from the killing blow and not from the clock.
        FightDto brawl = Fights.fight()
                .meleeFor(Players.CARL, Players.BOB, 15.0)
                .pause(31)
                .killFor(Players.ALICE, Players.BOB, 2.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(brawl, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("an arrow written with no shooter is a shot, not something dealt through something else")
    void aShotWithNoShooterIsAShot() {
        AttackDto arrow = List.copyOf(Fights.fight().anonymousShotFor(Players.ALICE, Players.BOB).build().attacks()).get(0);
        AttackDto blast = List.copyOf(Fights.fight().blastFor(Players.ALICE, Players.BOB, 6.0).build().attacks()).get(0);

        Assertions.assertThat(CaseAttribution.isShot(arrow)).isTrue();
        Assertions.assertThat(CaseAttribution.isIndirect(arrow)).isFalse();
        Assertions.assertThat(CaseAttribution.isExplosion(arrow)).isFalse();
        Assertions.assertThat(CaseAttribution.leavesEvidence(arrow)).as("not as explosives: as the shot it is").isFalse();
        Assertions.assertThat(CaseAttribution.isIndirect(blast)).isTrue();
        Assertions.assertThat(CaseAttribution.answerableFor(arrow)).as("still Alice's to answer for").contains(Players.ALICE);
    }

    @Test
    @DisplayName("a burn left behind by somebody who died is still theirs in blame, the share and the kill credit")
    void harmLeftBehindIsStillTheirsInBlame() {
        Fights lived = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .meleeFor(Players.BOB, Players.DANA, 4.0)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife()
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0).ofAnEarlierLife();
        FightDto flagged = lived.build();
        FightDto asIfThisLife = Fights.fight()
                .melee(Players.DANA, Players.BOB)
                .meleeFor(Players.BOB, Players.DANA, 4.0)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .kill(Players.DANA, Players.BOB)
                .hazard(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .hazardKill(Players.BOB, Players.DANA, Hazard.FIRE, 1.0)
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(flagged, Players.DANA, RULE)).containsExactly(Players.BOB);
        Assertions.assertThat(CaseAttribution.attacksOnVictim(flagged, Players.DANA, RULE))
                .extracting(AttackDto::damage)
                .containsExactlyElementsOf(CaseAttribution.attacksOnVictim(asIfThisLife, Players.DANA, RULE).stream().map(AttackDto::damage).toList());
        Assertions.assertThat(KillCredit.read(flagged, Players.DANA, RULE)).isEqualTo(KillCredit.read(asIfThisLife, Players.DANA, RULE));
        Assertions.assertThat(KillCredit.read(flagged, Players.DANA, RULE)).hasValueSatisfying(credit ->
                Assertions.assertThat(credit.killer()).contains(Players.BOB));
    }

    @Test
    @DisplayName("hits before a death the fight does not hold are on a life that ended: they name nobody for the next death")
    void hitsBeforeAnUnseenDeathNameNobody() {
        FightDto recorded = Fights.fight()
                .meleeFor(Players.BOB, Players.ALICE, 6.0)
                .diedUnseen(Players.ALICE)
                .killFor(Players.CARL, Players.ALICE, 2.0)
                .build();
        FightDto storedBeforeLives = Fights.fight()
                .meleeFor(Players.BOB, Players.ALICE, 6.0)
                .killFor(Players.CARL, Players.ALICE, 2.0)
                .livesNotRecorded()
                .build();

        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(recorded, Players.ALICE, RULE)).containsExactly(Players.CARL);
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(storedBeforeLives, Players.ALICE, RULE))
                .as("a fight stored before lives were kept cannot tell")
                .containsExactlyInAnyOrder(Players.BOB, Players.CARL);
    }
}
