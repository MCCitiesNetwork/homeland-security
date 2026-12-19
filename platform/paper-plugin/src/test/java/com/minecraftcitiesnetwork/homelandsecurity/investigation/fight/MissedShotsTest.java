package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.NearMiss;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalLong;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/** A shot that went past somebody becomes the attack that opens a fight, next to them. */
class MissedShotsTest {

    @Test
    @DisplayName("a miss opens a fight against the person it went past, recorded where it passed them")
    void aMissOpensAFightWhereItPassedThem() {
        FightManagerImp fights = new FightManagerImp();
        ShotDetails details = new ShotDetails(new byte[] {7, 7}, new byte[] {3}, 135.0F, -2.5F, OptionalLong.of(0L));
        ShotSegment shot = new ShotSegment(Players.ALICE, Players.OVERWORLD, 100.0D, 65.6D, 100.0D, 100.0D, 65.6D, 140.0D, 12L, true, details);
        NearMiss miss = new NearMiss(Players.BOB, 22.5D, 0.4D, 100.0D, 65.6D, 122.5D);

        AttackDto recorded = MissedShots.record(fights, () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE, shot, miss, Lawfulness.CRIME,
                new PlayerLives(), 12L);

        Assertions.assertThat(recorded).isInstanceOf(ProjectileAttackDto.class);
        ProjectileAttackDto attack = (ProjectileAttackDto) recorded;
        Assertions.assertThat(attack.wasHit()).isFalse();
        Assertions.assertThat(attack.damage()).isZero();
        Assertions.assertThat(attack.attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(attack.victimUniqueIdentifier()).isEqualTo(Players.BOB);
        Assertions.assertThat(attack.location().z()).as("closest approach, not impact").isEqualTo(122.5D);
        Assertions.assertThat(attack.distanceFromTarget()).isEqualTo(22.5D);
        Assertions.assertThat(attack.yawAngleAtShot()).isEqualTo(135.0D);
        Assertions.assertThat(attack.pitchAngleAtShot()).isEqualTo(-2.5D);
        Assertions.assertThat(attack.weaponBytes()).containsExactly(7, 7);
        Assertions.assertThat(attack.projectileBytes()).containsExactly(3);

        Collection<FightDto> open = fights.getFightsByAttacker(Players.ALICE);
        Assertions.assertThat(open).hasSize(1);
        Assertions.assertThat(open.iterator().next().involvedPlayers()).containsExactlyInAnyOrder(Players.ALICE, Players.BOB);
    }

    @Test
    void aShotWithNoDetailsStillRecords() {
        FightManagerImp fights = new FightManagerImp();
        ShotSegment shot = new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 12L);

        AttackDto recorded = MissedShots.record(
                fights, () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE, shot, new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10),
                Lawfulness.CRIME, new PlayerLives(), 12L);

        Assertions.assertThat(((ProjectileAttackDto) recorded).weaponBytes()).isEmpty();
        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).hasSize(1);
    }

    @Test
    @DisplayName("an arrow loosed before its archer died, passing somebody after, is of the life that ended")
    void aMissLoosedBeforeADeathIsOfTheLifeThatEnded() {
        PlayerLives lives = new PlayerLives();
        lives.died(Players.ALICE, 15L);
        ShotDetails firedBefore = new ShotDetails(new byte[] {7}, new byte[] {3}, 0.0F, 0.0F, OptionalLong.of(10L));
        ShotDetails firedAfter = new ShotDetails(new byte[] {7}, new byte[] {3}, 0.0F, 0.0F, OptionalLong.of(18L));
        NearMiss past = new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10);

        AttackDto before = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 20L, true, firedBefore), past, Lawfulness.CRIME, lives, 20L);
        AttackDto after = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 20L, true, firedAfter), past, Lawfulness.CRIME, lives, 20L);

        Assertions.assertThat(before.attackerLife()).as("the life her death ended").hasValue(0);
        Assertions.assertThat(after.attackerLife()).as("the life she came back to").hasValue(1);
    }

    @Test
    @DisplayName("a miss whose firing was not seen is taken as fired as it passed, in the life its shooter is in; it passes the life Bob is in")
    void aMissWithNoFiringSeenCountsNoDeath() {
        PlayerLives lives = new PlayerLives();
        lives.died(Players.ALICE, 15L);
        lives.died(Players.BOB, 5L);
        lives.died(Players.BOB, 8L);

        AttackDto miss = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 20L), new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10),
                Lawfulness.CRIME, lives, 20L);

        Assertions.assertThat(miss.attackerLife()).hasValue(1);
        Assertions.assertThat(miss.victimSideLife()).hasValue(2);
    }

    @Test
    @DisplayName("an arrow loosed before two of its archer's deaths is of the life before both")
    void aMissCountsEveryDeathSinceItWasLoosed() {
        PlayerLives lives = new PlayerLives();
        lives.died(Players.ALICE, 12L);
        lives.died(Players.ALICE, 16L);
        ShotDetails firedBefore = new ShotDetails(new byte[] {7}, new byte[] {3}, 0.0F, 0.0F, OptionalLong.of(10L));

        AttackDto miss = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 20L, true, firedBefore),
                new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10), Lawfulness.CRIME, lives, 20L);

        Assertions.assertThat(miss.attackerLife()).hasValue(0);
    }

    @Test
    @DisplayName("an arrow a dead archer loosed tells nobody as it passes, holds her in no fight, and leaves her first blow after to be told")
    void aDeadArchersMissOpensNothing() {
        PlayerLives lives = new PlayerLives();
        lives.died(Players.ALICE, 15L);
        FightManagerImp fights = new FightManagerImp();
        List<String> heard = new ArrayList<>();
        FirstExchangeObserver observer = new FirstExchangeObserver() {
            @Override
            public void onFirstExchange(@NotNull AttackDto opening, @NotNull FightDto fight) {
                heard.add("first " + opening.attackerLife().orElse(-1));
            }

            @Override
            public void onBlow(@NotNull AttackDto blow, @NotNull FightDto fight) {
                heard.add("blow " + blow.attackerLife().orElse(-1));
            }
        };
        ShotDetails loosedBefore = new ShotDetails(new byte[] {7}, new byte[] {3}, 0.0F, 0.0F, OptionalLong.of(10L));

        MissedShots.record(fights, () -> FightLimits.DEFAULT, observer,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 20L, true, loosedBefore),
                new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10), Lawfulness.CRIME, lives, 20L);

        Assertions.assertThat(heard).as("nobody told of a fight with somebody who is dead").isEmpty();
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPlayer(Players.ALICE)).thenReturn(Mockito.mock(Player.class));
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(Mockito.mock(Player.class));
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.ALICE))
                .as("the archer, back, is in no fight").isFalse();

        AttackDto punch = WeaponAttackDto.of(TimestampDto.now(), Players.ALICE, Players.BOB,
                LocationDto.of(Players.OVERWORLD, 0, 0, 10), true, 2.0D, false, new byte[0]);
        ((RecordedAttack) punch).answers(Players.ALICE, Players.BOB, Lawfulness.CRIME);
        ((RecordedAttack) punch).inLives(lives.life(Players.ALICE), lives.life(Players.BOB));
        FightRouting.recordDamage(fights, () -> FightLimits.DEFAULT, punch, observer, lives::life);

        Assertions.assertThat(heard).as("her first blow in the life she came back to").containsExactly("first 1");
    }

    @Test
    @DisplayName("an arrow whose archer died after it passed, before it was recorded, is of the life it was loosed in")
    void aMissRecordedAfterItsArcherDiedIsOfTheLifeItWasLoosedIn() {
        PlayerLives lives = new PlayerLives();
        ShotDetails loosed = new ShotDetails(new byte[] {7}, new byte[] {3}, 0.0F, 0.0F, OptionalLong.of(10L));
        lives.died(Players.ALICE, 13L);

        AttackDto miss = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 12L, true, loosed),
                new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10), Lawfulness.CRIME, lives, 14L);

        Assertions.assertThat(miss.attackerLife()).hasValue(0);
    }

    @Test
    @DisplayName("a miss past somebody who died after it passed, before it was recorded, passed the life they were in then")
    void aMissRecordedAfterItsTargetDiedPassedTheLifeTheyWereIn() {
        PlayerLives lives = new PlayerLives();
        lives.died(Players.BOB, 13L);

        AttackDto miss = MissedShots.record(new FightManagerImp(), () -> FightLimits.DEFAULT, FirstExchangeObserver.NONE,
                new ShotSegment(Players.ALICE, Players.OVERWORLD, 0, 0, 0, 0, 0, 30, 12L), new NearMiss(Players.BOB, 10.0D, 0.0D, 0, 0, 10),
                Lawfulness.CRIME, lives, 14L);

        Assertions.assertThat(miss.victimSideLife()).hasValue(0);
    }
}
