package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static net.democracycraft.homelandSecurity.fixtures.Fights.fight;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which hit a death was the end of.
 * <p>
 * The flag used to be set at damage time from {@code health - finalDamage <= 0}, before the event
 * had finished resolving - so hits that a totem, an absorption heart or a later handler saved
 * somebody from were on record as having killed them. One victim in production is marked as dying
 * five times in twenty-six seconds while still fighting.
 */
class KillingBlowsTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;

    @Test
    @DisplayName("the hit they died to is the last one they took")
    void theLastHitTakenIsTheKillingBlow() {
        Fights brawl = fight().melee(CARL, BOB).melee(ALICE, BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, BOB, RULE, diedAt);

        AttackDto killingBlow = LethalAttacks.lastLethalOn(fight, BOB);
        assertThat(killingBlow).isNotNull();
        assertThat(killingBlow.getVictimUniqueIdentifier()).isEqualTo(BOB);
        assertThat(fight.getAttacks()).filteredOn(AttackDto::wasLethal)
                .as("exactly one hit killed them")
                .hasSize(1);
    }

    @Test
    @DisplayName("a hit they walked away from is not marked at all")
    void nothingIsMarkedWhenTheLastHitIsTooOld() {
        // Beaten to their last heart, walked off, died half an hour later to something the fight
        // never recorded. The old punch is still on record and must not be dressed up as the kill.
        Fights brawl = fight().melee(ALICE, BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs() + 1_800_000L);
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, BOB, RULE, diedAt);

        assertThat(LethalAttacks.lastLethalOn(fight, BOB)).isNull();
    }

    @Test
    void aFightHoldingNoHitOnThemMarksNothing() {
        Fights brawl = fight().melee(ALICE, CARL);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, BOB, RULE, diedAt);

        assertThat(fight.getAttacks()).noneMatch(AttackDto::wasLethal);
    }

    @Test
    @DisplayName("a hit that never landed is never the killing blow")
    void aMissIsNotTheKillingBlow() {
        Fights brawl = fight().melee(ALICE, BOB).miss(CARL, BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, BOB, RULE, diedAt);

        AttackDto killingBlow = LethalAttacks.lastLethalOn(fight, BOB);
        assertThat(killingBlow).isNotNull();
        assertThat(killingBlow.wasHit()).isTrue();
    }

    @Test
    @DisplayName("a fall somebody was launched into is the blow they died to")
    void aHazardIsStampedAsTheKillingBlow() {
        Fights launch = fight().pull(ALICE, BOB).hazard(ALICE, BOB, Hazard.FALL, 18.0);
        TimestampDto diedAt = TimestampDto.of(launch.nextTimestampMs());
        FightDto fight = launch.build();

        KillingBlows.stamp(fight, BOB, RULE, diedAt);

        assertThat(LethalAttacks.lastLethalOn(fight, BOB))
                .as("the pull dealt nothing and is filed as not having hit, so it is never the blow")
                .isInstanceOf(HazardAttackDto.class);
    }
}
