package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import net.democracycraft.homelandSecurity.fixtures.Players;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import java.util.ArrayList;
import java.util.List;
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

    @Test
    @DisplayName("a bystander in the same brawl is not a suspect")
    void bystanderInTheSameBrawlIsNotASuspect() {
        // ALICE kills BOB. CARL and DANA trade blows in the same fight, having touched neither.
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .melee(CARL, DANA)
                .melee(DANA, CARL)
                .kill(ALICE, BOB)
                .build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("only the person who actually struck BOB is a suspect")
                .containsExactly(ALICE);
    }

    @Test
    @DisplayName("an arrow that missed does not make you a suspect")
    void aMissOnTheVictimIsNotEnough() {
        // A projectile is recorded against whoever it landed near so the arrow can become evidence.
        // An arrow at the scene is not a killing.
        FightDto brawl = fight().kill(ALICE, BOB).miss(CARL, BOB).build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .containsExactly(ALICE);
    }

    @Test
    void theVictimIsNeverTheirOwnPerpetrator() {
        FightDto brawl = fight().melee(BOB, ALICE).kill(ALICE, BOB).melee(BOB, BOB).build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .containsExactly(ALICE);
    }

    @Test
    void aMobKillNamesNobody() {
        FightDto brawl = fight().mobKill(BOB, "ZOMBIE").build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE)).isEmpty();
    }

    @Test
    void anEmptyFightNamesNobody() {
        assertThat(CaseAttribution.resolvePerpetratorIds(fight().build(), BOB, RULE)).isEmpty();
    }

    @Test
    @DisplayName("suspects are listed in first-strike order")
    void suspectsAreInFirstStrikeOrder() {
        FightDto brawl = fight().meleeFor(CARL, BOB, 5.0).meleeFor(ALICE, BOB, 10.0).killFor(CARL, BOB, 5.0).build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("a LinkedHashSet keeps the order a detective first sees them in")
                .containsExactly(CARL, ALICE);
    }

    @Test
    void anAttackerWhoStruckTwiceAppearsOnce() {
        FightDto brawl = fight().melee(ALICE, BOB).melee(ALICE, BOB).kill(ALICE, BOB).build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE)).containsExactly(ALICE);
    }

    @Test
    void attacksOnVictimKeepsOnlyLandedHitsOnThatPerson() {
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .melee(CARL, DANA)
                .miss(CARL, BOB)
                .melee(ALICE, BOB)
                .build();

        assertThat(CaseAttribution.attacksOnVictim(brawl, BOB, RULE))
                .as("two landed hits on BOB; the miss and the hit on DANA are not this case")
                .hasSize(2)
                .allSatisfy(attack -> {
                    assertThat(attack.getVictimUniqueIdentifier()).isEqualTo(BOB);
                    assertThat(attack.wasHit()).isTrue();
                });
    }

    @Test
    @DisplayName("attacksInvolving reads the exchange both ways")
    void attacksInvolvingIncludesWhatTheDeceasedDidBack() {
        // A detective tells a murder from a fight somebody lost by what the deceased did back.
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .melee(CARL, DANA)
                .build();

        assertThat(CaseAttribution.attacksInvolving(brawl, BOB))
                .as("BOB's hit on ALICE counts; CARL hitting DANA is another quarrel entirely")
                .hasSize(2);
    }

    @Test
    void attacksInvolvingIncludesAMobHitOnTheDeceased() {
        FightDto brawl = fight().mobHit(BOB, "SKELETON").melee(CARL, DANA).build();

        assertThat(CaseAttribution.attacksInvolving(brawl, BOB)).hasSize(1);
    }

    @Test
    void attacksInvolvingExcludesAnExchangeBetweenTwoThirdParties() {
        FightDto brawl = fight().melee(CARL, DANA).melee(DANA, CARL).build();

        assertThat(CaseAttribution.attacksInvolving(brawl, BOB)).isEmpty();
    }

    @Test
    @DisplayName("case participants are the parties to this death, not everyone in the fight")
    void caseParticipantsExcludeBystanders() {
        FightDto brawl = fight()
                .melee(BOB, ALICE)
                .kill(ALICE, BOB)
                .melee(CARL, DANA)
                .build();

        assertThat(CaseAttribution.caseParticipantIds(brawl, BOB))
                .as("the fight touched four people; this death involved two")
                .containsExactlyInAnyOrder(ALICE, BOB);
    }

    @Test
    void caseParticipantsIncludeTheDeceased() {
        FightDto brawl = fight().kill(ALICE, BOB).build();

        assertThat(CaseAttribution.caseParticipantIds(brawl, BOB)).contains(BOB);
    }

    @Test
    @DisplayName("a miss still counts as participation, but not as blame")
    void aMissMakesYouAParticipantButNotASuspect() {
        // attacksInvolving does not filter on wasHit, so the arrow's owner is part of the case file
        // even though attacksOnVictim - and so blame - excludes them.
        FightDto brawl = fight().kill(ALICE, BOB).miss(CARL, BOB).build();

        assertThat(CaseAttribution.caseParticipantIds(brawl, BOB)).contains(CARL);
        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE)).doesNotContain(CARL);
    }

    @Test
    @DisplayName("a hit older than the window is not part of this death")
    void aHitFromBeforeTheWindowIsNotBlamed() {
        // CARL punches BOB and walks away. The brawl around BOB carries on, so the fight is still
        // alive an hour later - and it was a cactus that killed him, not CARL.
        FightDto brawl = fight()
                .melee(CARL, BOB)
                .pause(3600)
                .melee(ALICE, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("an hour-old punch had nothing to do with how they died")
                .containsExactly(ALICE);
    }

    @Test
    @DisplayName("nobody is blamed when the killing blow was not a player's")
    void beatenToOneHeartThenKilledBySomethingElseBlamesNobody() {
        // The scenario the window alone does not cover: it happens inside thirty seconds.
        FightDto brawl = fight()
                .meleeFor(ALICE, BOB, 18.0)
                .mobKill(BOB, "CACTUS")
                .build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("beating somebody to their last heart is not killing them")
                .isEmpty();
    }

    @Test
    @DisplayName("a tap far under a fair share is not a murderer")
    void aTapIsNotAMurder() {
        // CVReaper and GPXL72 on TequilaSalad: 0.59 against 22.40, and both were charged the same.
        FightDto brawl = fight()
                .meleeFor(CARL, BOB, 0.59)
                .killFor(ALICE, BOB, 22.40)
                .build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("2.6% of the damage is not the same act as the blow that killed him")
                .containsExactly(ALICE);
    }

    @Test
    @DisplayName("everyone in a mob killing is blamed, however many of them there are")
    void aFairShareScalesWithTheSizeOfTheMob() {
        // Eight people are an eighth each, so any fixed threshold excuses all of them. Measured
        // against an even split, an eighth is exactly a fair share.
        Fights brawl = fight();
        List<UUID> mob = new ArrayList<>();
        for (int member = 0; member < 8; member++) {
            UUID attacker = Players.named("mob-" + member);
            mob.add(attacker);
            brawl.meleeFor(attacker, BOB, 2.5);
        }
        brawl.killFor(mob.get(0), BOB, 2.5);

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl.build(), BOB, RULE))
                .as("a mob killing is a mob killing")
                .containsExactlyInAnyOrderElementsOf(mob);
    }

    @Test
    @DisplayName("the killer is blamed even when somebody else did nearly all of it")
    void theKillerIsAlwaysBlamed() {
        FightDto brawl = fight()
                .meleeFor(ALICE, BOB, 19.0)
                .killFor(CARL, BOB, 1.0)
                .build();

        assertThat(CaseAttribution.resolvePerpetratorIds(brawl, BOB, RULE))
                .as("landing the blow that killed them is never too small a part to answer for")
                .containsExactlyInAnyOrder(ALICE, CARL);
    }
}
