package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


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
    @DisplayName("killed in a duel and killed again at once: the second blow is stamped, and blame names its killer")
    void aSecondDeathAtOnceIsStampedOnItsOwnBlow() {
        Fights twice = Fights.fight().lawfulKillFor(Players.ALICE, Players.BOB, 20.0).melee(Players.ALICE, Players.BOB);
        TimestampDto diedAt = TimestampDto.of(twice.nextTimestampMs());
        FightDto fight = twice.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Assertions.assertThat(fight.attacks()).extracting(AttackDto::wasLethal).containsExactly(true, true);
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.BOB, RULE)).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("the hit they died to is the last one they took")
    void theLastHitTakenIsTheKillingBlow() {
        Fights brawl = Fights.fight().melee(Players.CARL, Players.BOB).melee(Players.ALICE, Players.BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Optional<AttackDto> killingBlow = LethalAttacks.lastLethalOn(fight, Players.BOB);
        Assertions.assertThat(killingBlow).isPresent();
        Assertions.assertThat(killingBlow.orElseThrow().victimUniqueIdentifier()).isEqualTo(Players.BOB);
        Assertions.assertThat(fight.attacks()).filteredOn(AttackDto::wasLethal)
                .as("exactly one hit killed them")
                .hasSize(1);
    }

    @Test
    @DisplayName("a hit they walked away from is not marked at all")
    void nothingIsMarkedWhenTheLastHitIsTooOld() {
        // Beaten to their last heart, walked off, died half an hour later to something the fight
        // never recorded. The old punch is still on record and must not be dressed up as the kill.
        Fights brawl = Fights.fight().melee(Players.ALICE, Players.BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs() + 1_800_000L);
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Assertions.assertThat(LethalAttacks.lastLethalOn(fight, Players.BOB)).isEmpty();
    }

    @Test
    void aFightHoldingNoHitOnThemMarksNothing() {
        Fights brawl = Fights.fight().melee(Players.ALICE, Players.CARL);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Assertions.assertThat(fight.attacks()).noneMatch(AttackDto::wasLethal);
    }

    @Test
    @DisplayName("a hit that never landed is never the killing blow")
    void aMissIsNotTheKillingBlow() {
        Fights brawl = Fights.fight().melee(Players.ALICE, Players.BOB).miss(Players.CARL, Players.BOB);
        TimestampDto diedAt = TimestampDto.of(brawl.nextTimestampMs());
        FightDto fight = brawl.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Optional<AttackDto> killingBlow = LethalAttacks.lastLethalOn(fight, Players.BOB);
        Assertions.assertThat(killingBlow).isPresent();
        Assertions.assertThat(killingBlow.orElseThrow().wasHit()).isTrue();
    }

    @Test
    @DisplayName("a fall somebody was launched into is the blow they died to")
    void aHazardIsStampedAsTheKillingBlow() {
        Fights launch = Fights.fight().pull(Players.ALICE, Players.BOB).hazard(Players.ALICE, Players.BOB, Hazard.FALL, 18.0);
        TimestampDto diedAt = TimestampDto.of(launch.nextTimestampMs());
        FightDto fight = launch.build();

        KillingBlows.stamp(fight, Players.BOB, RULE, diedAt);

        Assertions.assertThat(LethalAttacks.lastLethalOn(fight, Players.BOB))
                .as("the pull dealt nothing and is filed as not having hit, so it is never the blow")
                .containsInstanceOf(HazardAttackDto.class);
    }
}
