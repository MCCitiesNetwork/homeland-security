package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.FightManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.NearMiss;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotDetails;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotSegment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collection;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;

/** A shot that went past somebody becomes the attack that opens a fight, next to them. */
class MissedShotsTest {

    @Test
    @DisplayName("a miss opens a fight against the person it went past, recorded where it passed them")
    void aMissOpensAFightWhereItPassedThem() {
        FightManagerImp fights = new FightManagerImp();
        ShotDetails details = new ShotDetails(new byte[] {7, 7}, new byte[] {3}, 135.0F, -2.5F);
        ShotSegment shot = new ShotSegment(ALICE, OVERWORLD, 100.0D, 65.6D, 100.0D, 100.0D, 65.6D, 140.0D, 12L, true, details);
        NearMiss miss = new NearMiss(BOB, 22.5D, 0.4D, 100.0D, 65.6D, 122.5D);

        AttackDto recorded = MissedShots.record(fights, FirstExchangeObserver.NONE, shot, miss);

        assertThat(recorded).isInstanceOf(ProjectileAttackDto.class);
        ProjectileAttackDto attack = (ProjectileAttackDto) recorded;
        assertThat(attack.wasHit()).isFalse();
        assertThat(attack.getDamage()).isZero();
        assertThat(attack.getAttackerUniqueIdentifier()).isEqualTo(ALICE);
        assertThat(attack.getVictimUniqueIdentifier()).isEqualTo(BOB);
        assertThat(attack.getLocation().z()).as("closest approach, not impact").isEqualTo(122.5D);
        assertThat(attack.distanceFromTarget()).isEqualTo(22.5D);
        assertThat(attack.yawAngleAtShot()).isEqualTo(135.0D);
        assertThat(attack.pitchAngleAtShot()).isEqualTo(-2.5D);
        assertThat(attack.getWeaponBytes()).containsExactly(7, 7);
        assertThat(attack.getProjectileBytes()).containsExactly(3);

        Collection<FightDto> open = fights.getFightsByAttacker(ALICE);
        assertThat(open).hasSize(1);
        assertThat(open.iterator().next().getInvolvedPlayers()).containsExactlyInAnyOrder(ALICE, BOB);
    }

    @Test
    void aShotWithNoDetailsStillRecords() {
        FightManagerImp fights = new FightManagerImp();
        ShotSegment shot = new ShotSegment(ALICE, OVERWORLD, 0, 0, 0, 0, 0, 30, 12L);

        AttackDto recorded = MissedShots.record(fights, FirstExchangeObserver.NONE, shot, new NearMiss(BOB, 10.0D, 0.0D, 0, 0, 10));

        assertThat(((ProjectileAttackDto) recorded).getWeaponBytes()).isEmpty();
        assertThat(fights.getFightsByAttacker(ALICE)).hasSize(1);
    }
}
