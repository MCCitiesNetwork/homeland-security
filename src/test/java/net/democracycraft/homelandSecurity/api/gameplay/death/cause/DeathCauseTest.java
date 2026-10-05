package net.democracycraft.homelandSecurity.api.gameplay.death.cause;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DeathCauseTest {

    @Test
    @DisplayName("the lethal hit outranks the counts")
    void theLethalHitOutranksTheCounts() {
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .melee(ALICE, BOB)
                .melee(ALICE, BOB)
                .shotKill(CARL, BOB)
                .build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.SHOT);
    }

    @Test
    @DisplayName("a lethal hit on somebody else is ignored")
    void aLethalHitOnSomebodyElseIsIgnored() {
        // The victim-scoping fix. Reading the cause off every hit in the fight meant the lethal blow
        // it preferred could be an entirely different person's death.
        FightDto brawl = fight()
                .shotKill(CARL, DANA)
                .melee(ALICE, BOB)
                .melee(ALICE, BOB)
                .build();

        assertThat(DeathCause.fromFight(brawl, BOB))
                .as("BOB was only ever hit with a weapon; DANA's death by arrow is not BOB's cause")
                .isEqualTo(DeathCause.MELEE);
    }

    @Test
    @DisplayName("the LAST lethal hit decides, not the first")
    void theLastLethalHitDecides() {
        // A fight outlives a death that opened no case, so the killing being explained is the most
        // recent one.
        //
        // This is the contract that MurderInvestigationPersistenceService.resolveLethalLocation
        // currently breaks: it takes the FIRST lethal attack, and does not scope to the victim
        // either, so on reload a second victim's crime scene is rebuilt at the first victim's body.
        FightDto brawl = fight()
                .shotKill(CARL, BOB)
                .kill(ALICE, BOB)
                .build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.MELEE);
    }

    @Test
    void killedByAMob() {
        assertThat(DeathCause.fromFight(fight().mobKill(BOB, "ZOMBIE").build(), BOB))
                .isEqualTo(DeathCause.ENTITY);
    }

    @Test
    void noAttacksOnThisVictimIsUnknown() {
        assertThat(DeathCause.fromFight(fight().melee(CARL, DANA).build(), BOB))
                .isEqualTo(DeathCause.UNKNOWN);
    }

    @Test
    void anEmptyFightIsUnknown() {
        assertThat(DeathCause.fromFight(fight().build(), BOB)).isEqualTo(DeathCause.UNKNOWN);
    }

    @Test
    @DisplayName("with no lethal hit, projectiles win the tie-break")
    void projectilesWinTheTieBreak() {
        FightDto brawl = fight().shot(CARL, BOB).shot(CARL, BOB).melee(ALICE, BOB).build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.SHOT);
    }

    @Test
    void weaponBeatsEntityWithNoProjectile() {
        FightDto brawl = fight().melee(ALICE, BOB).mobHit(BOB, "ZOMBIE").build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.MELEE);
    }

    @Test
    @DisplayName("an attack is counted once, by its most specific type")
    void anAttackIsCountedOnceByItsMostSpecificType() {
        // The attack types nest: ProjectileAttackDto -> WeaponAttackDto -> AttackerAttackDto ->
        // EntityAttackDto. Counting the buckets with instanceof put every player attack into the
        // entity bucket as well, which made entity >= weapon >= projectile true by construction.
        // One arrow and one punch has to read as a shot, not as a mob kill.
        FightDto brawl = fight().shot(CARL, BOB).build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.SHOT);
    }

    @Test
    @DisplayName("one zombie bite does not turn a beating into a mob kill")
    void oneMobHitDoesNotOutweighABeating() {
        FightDto brawl = fight()
                .melee(ALICE, BOB)
                .melee(ALICE, BOB)
                .melee(ALICE, BOB)
                .mobHit(BOB, "ZOMBIE")
                .build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.MELEE);
    }

    @Test
    @DisplayName("a lethal hit that did not land is not the killing blow")
    void aLethalHitThatMissedIsNotTheKillingBlow() {
        // There were two answers to "which hit killed them" and they disagreed: this one took the
        // first lethal record in the whole fight and did not care whether it landed, while
        // SelfDefenceResolver took the last one on the named victim and required a hit. Both now go
        // through LethalAttacks.
        //
        // The zombie killed BOB. The later record flagged lethal but not landed is contradictory
        // data, not a killing, so it must not override the mob kill.
        FightDto brawl = fight().mobKill(BOB, "ZOMBIE").lethalMiss(ALICE, BOB).build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.ENTITY);
    }

    @Test
    @DisplayName("a lethal hit on another victim does not become this victim's killing blow")
    void aLethalHitOnAnotherVictimIsNotTheKillingBlow() {
        // The crime-scene reload had the same defect and rebuilt the second victim's scene at the
        // first victim's body. Both call sites now share LethalAttacks, so this pins that too.
        FightDto brawl = fight().shotKill(CARL, DANA).mobKill(BOB, "ZOMBIE").build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.ENTITY);
    }

    @Test
    @DisplayName("a fall somebody was launched into is a hazard, not a creature and not a shot")
    void aHazardKillingBlowIsAHazard() {
        // A hazard attack is an entity attack by inheritance, and the pull that launched them is a
        // projectile record. Matched in the wrong order this read as "killed by a creature".
        FightDto launch = fight()
                .pull(ALICE, BOB)
                .hazardKill(ALICE, BOB, Hazard.FALL, 18.0)
                .build();

        assertThat(DeathCause.fromFight(launch, BOB)).isEqualTo(DeathCause.HAZARD);
    }

    @Test
    @DisplayName("hazard damage they survived does not outrank the blow that killed them")
    void aSurvivedHazardDoesNotDecideTheCause() {
        FightDto brawl = fight()
                .hazard(ALICE, BOB, Hazard.LAVA, 4.0)
                .hazard(ALICE, BOB, Hazard.FIRE, 1.0)
                .kill(CARL, BOB)
                .build();

        assertThat(DeathCause.fromFight(brawl, BOB)).isEqualTo(DeathCause.MELEE);
    }
}
