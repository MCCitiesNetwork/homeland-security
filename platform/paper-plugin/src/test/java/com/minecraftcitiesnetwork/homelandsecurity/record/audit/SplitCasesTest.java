package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.UUID;

/**
 * Bob attacks Alice and kills her; Carl, told he may step in, kills Bob. Before 2.0.0 the two deaths
 * were two cases, the notice in Alice's and Carl's blows in Bob's.
 */
class SplitCasesTest {

    private static final AttributionRule RULE = AttributionRule.DEFAULT;
    private static final UUID BOB = Players.BOB;
    private static final UUID ALICE = Players.ALICE;
    private static final UUID CARL = Players.CARL;

    /** Alice's case: Bob opens on her, Carl is told, Bob kills her two seconds in. */
    private static SplitCases.StoredCase alicesCase(boolean told, UUID killer) {
        Fights fight = Fights.fight().livesNotRecorded().melee(BOB, ALICE);
        if (told) {
            fight.told(BOB, ALICE, CARL);
        }
        return new SplitCases.StoredCase(fight.melee(BOB, ALICE).kill(killer, ALICE).build(), ALICE);
    }

    /** Bob's case: Carl's first blow lands this many seconds after Alice died, and kills Bob. */
    private static SplitCases.StoredCase bobsCase(long secondsAfter) {
        return new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(2 + secondsAfter)
                .melee(CARL, BOB).melee(BOB, CARL).kill(CARL, BOB).build(), BOB);
    }

    @Test
    @DisplayName("A told bystander who strikes the killer eight seconds after the death is cleared")
    void steppingInJustTooLate() {
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(true, BOB))).isTrue();
    }

    @Test
    @DisplayName("At the grace itself, as the live rule has it, but not past it, nor in the second of the death")
    void onlyWhatIsFirm() {
        Assertions.assertThat(cleared(bobsCase(10), CARL, RULE, alicesCase(true, BOB))).isTrue();
        Assertions.assertThat(cleared(bobsCase(11), CARL, RULE, alicesCase(true, BOB))).isFalse();
        Assertions.assertThat(cleared(bobsCase(0), CARL, RULE, alicesCase(true, BOB))).isFalse();
    }

    @Test
    @DisplayName("Not when nobody told them, or somebody else killed her")
    void onlyATellingAndTheAttackersKill() {
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(false, BOB))).isFalse();
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(true, Players.DANA))).isFalse();
    }

    @Test
    @DisplayName("Not when the bystander was already fighting the killer, in another case just before")
    void notWhenTheyStruckEarlierInAnotherCase() {
        SplitCases.StoredCase danas = new SplitCases.StoredCase(Fights.fight().livesNotRecorded()
                .melee(CARL, BOB).melee(BOB, Players.DANA).kill(BOB, Players.DANA).build(), Players.DANA);
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(true, BOB), danas)).isFalse();
        SplitCases.StoredCase danasLater = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(20)
                .melee(BOB, CARL).melee(CARL, BOB).melee(BOB, Players.DANA).kill(BOB, Players.DANA).build(), Players.DANA);
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(true, BOB), danasLater))
                .as("blows elsewhere after the step-in, the killer's first").isTrue();
        AttributionRule shortWindow = new AttributionRule(5_000L, RULE.fairShareFraction(), true, RULE.stepInGraceMs());
        Assertions.assertThat(cleared(bobsCase(8), CARL, shortWindow, alicesCase(true, BOB), danas))
                .as("an exchange a lull longer than the window ended decides nothing").isTrue();
        SplitCases.StoredCase bobsEarlierDeath = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(4)
                .melee(CARL, BOB).kill(CARL, BOB).build(), BOB);
        Assertions.assertThat(cleared(bobsCase(8), CARL, RULE, alicesCase(true, BOB), danas, bobsEarlierDeath))
                .as("Bob's death ends the exchange: Carl fought the life Bob lost").isTrue();
    }

    @Test
    @DisplayName("Not when the bystander struck the killer, died, and was told after they came back")
    void theirOwnDeathEndsNothing() {
        SplitCases.StoredCase danas = new SplitCases.StoredCase(Fights.fight().livesNotRecorded()
                .melee(CARL, BOB).pause(5).melee(BOB, Players.DANA).kill(BOB, Players.DANA).build(), Players.DANA);
        SplitCases.StoredCase carlsDeath = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(1)
                .melee(Players.DANA, CARL).kill(Players.DANA, CARL).build(), CARL);
        SplitCases.StoredCase alicesLater = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(3)
                .melee(BOB, ALICE).told(BOB, ALICE, CARL).melee(BOB, ALICE).kill(BOB, ALICE).build(), ALICE);
        Assertions.assertThat(cleared(bobsCase(6), CARL, RULE, alicesLater, carlsDeath))
                .as("told after he came back, and stepping in three seconds after her death").isTrue();
        Assertions.assertThat(cleared(bobsCase(6), CARL, RULE, alicesLater, carlsDeath, danas))
                .as("he opened on Bob before he died, and that exchange was still going").isFalse();
    }

    @Test
    @DisplayName("Not when the killer struck the bystander first")
    void notWhenStruckFirst() {
        SplitCases.StoredCase bobs = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(8)
                .melee(BOB, CARL).melee(CARL, BOB).kill(CARL, BOB).build(), BOB);
        Assertions.assertThat(cleared(bobs, CARL, RULE, alicesCase(true, BOB))).isFalse();
    }

    @Test
    @DisplayName("Not with no grace, and never a case recorded with lives")
    void onlyOldCasesAndAGrace() {
        AttributionRule noGrace = new AttributionRule(RULE.windowMs(), RULE.fairShareFraction(), true, 0L);
        Assertions.assertThat(cleared(bobsCase(8), CARL, noGrace, alicesCase(true, BOB))).isFalse();
        AttributionRule noDefendingOthers = new AttributionRule(RULE.windowMs(), RULE.fairShareFraction(), false, RULE.stepInGraceMs());
        Assertions.assertThat(cleared(bobsCase(8), CARL, noDefendingOthers, alicesCase(true, BOB)))
                .as("a point filed while defending others was off").isFalse();
        SplitCases.StoredCase withLives = new SplitCases.StoredCase(Fights.fight().pause(10)
                .melee(CARL, BOB).kill(CARL, BOB).build(), BOB);
        Assertions.assertThat(cleared(withLives, CARL, RULE, alicesCase(true, BOB))).isFalse();
    }

    @Test
    @DisplayName("A told bystander who stepped in while she lived, and fought on after she died, is cleared")
    void steppingInInTime() {
        SplitCases.StoredCase alices = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().melee(BOB, ALICE)
                .told(BOB, ALICE, CARL).melee(CARL, BOB).melee(BOB, ALICE).kill(BOB, ALICE).build(), ALICE);
        Assertions.assertThat(cleared(bobsCase(12), CARL, RULE, alices)).isTrue();
        Assertions.assertThat(cleared(bobsCase(12), CARL, new AttributionRule(RULE.windowMs(), RULE.fairShareFraction(), false, RULE.stepInGraceMs()), alices))
                .as("defending others off").isFalse();
        Assertions.assertThat(cleared(bobsCase(40), CARL, RULE, alices)).as("after a lull").isFalse();
        SplitCases.StoredCase bobFirst = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().melee(BOB, ALICE)
                .told(BOB, ALICE, CARL).melee(BOB, CARL).melee(CARL, BOB).kill(BOB, ALICE).build(), ALICE);
        Assertions.assertThat(cleared(bobsCase(5), CARL, RULE, bobFirst)).as("Bob struck Carl first").isFalse();
    }

    /** Carl's case: Bob opens on him and kills him two seconds in. */
    private static SplitCases.StoredCase carlsCase(boolean bobOpened) {
        Fights fight = Fights.fight().livesNotRecorded();
        fight = bobOpened ? fight.melee(BOB, CARL).melee(CARL, BOB) : fight.melee(CARL, BOB).melee(BOB, CARL);
        return new SplitCases.StoredCase(fight.kill(BOB, CARL).build(), CARL);
    }

    @Test
    @DisplayName("A burn the dead victim left behind that kills the one who opened on them is cleared")
    void harmLeftBehind() {
        SplitCases.StoredCase burnt = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(5)
                .hazard(CARL, BOB, Hazard.FIRE, 1.0D).hazardKill(CARL, BOB, Hazard.FIRE, 1.0D).build(), BOB);
        Assertions.assertThat(cleared(burnt, CARL, RULE, carlsCase(true))).isTrue();
        Assertions.assertThat(cleared(burnt, CARL, RULE, carlsCase(false))).isFalse();
    }

    @Test
    @DisplayName("A blow long after the respawn is a fight of its own")
    void afterTheRespawn() {
        SplitCases.StoredCase later = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(20)
                .melee(CARL, BOB).kill(CARL, BOB).build(), BOB);
        Assertions.assertThat(cleared(later, CARL, RULE, carlsCase(true))).isFalse();
    }

    @Test
    @DisplayName("Two players killing each other at once are two fights, not one split")
    void aDeathAfterTheFirstHitIsNoNeighbour() {
        SplitCases.StoredCase bobs = new SplitCases.StoredCase(Fights.fight().livesNotRecorded()
                .melee(CARL, BOB).melee(CARL, BOB).kill(CARL, BOB).build(), BOB);
        SplitCases.StoredCase carls = new SplitCases.StoredCase(Fights.fight().livesNotRecorded()
                .melee(BOB, CARL).pause(1).kill(BOB, CARL).build(), CARL);
        Assertions.assertThat(cleared(bobs, CARL, RULE, carls)).isFalse();
        Assertions.assertThat(cleared(carls, BOB, RULE, bobs)).isFalse();
    }

    @Test
    @DisplayName("Not a bystander who died between the telling and their first blow: the notice told another life")
    void notAfterTheirOwnDeath() {
        SplitCases.StoredCase carlDied = new SplitCases.StoredCase(Fights.fight().livesNotRecorded().pause(5)
                .kill(Players.DANA, CARL).build(), CARL);
        SplitCases.StoredCase bobs = bobsCase(8);
        SplitCases.StoredCase alices = alicesCase(true, BOB);
        NavigableMap<Long, List<SplitCases.StoredCase>> byDeath = SplitCases.byDeath(List.of(bobs, alices, carlDied));
        Assertions.assertThat(SplitCases.cleared(bobs, CARL, RULE, List.of(alices), byDeath, ZoneOffset.UTC)).isFalse();
        Assertions.assertThat(SplitCases.cleared(bobs, CARL, RULE, List.of(alices), byDeath, ZoneOffset.ofHours(8)))
                .as("read in a zone the hits were not written in, the notice lands hours after the death and misses it")
                .isTrue();
    }

    /** Whether the point is cleared, with these cases and no others on record. */
    private static boolean cleared(SplitCases.StoredCase one, UUID charged, AttributionRule rule, SplitCases.StoredCase... before) {
        List<SplitCases.StoredCase> all = new ArrayList<>(List.of(before));
        all.add(one);
        return SplitCases.cleared(one, charged, rule, List.of(before), SplitCases.byDeath(all), ZoneOffset.UTC);
    }

    @Test
    @DisplayName("A case's neighbours are the deaths just before it that share a player")
    void neighbours() {
        SplitCases.StoredCase alices = alicesCase(true, BOB);
        SplitCases.StoredCase bobs = bobsCase(8);
        SplitCases.StoredCase strangers = new SplitCases.StoredCase(Fights.fight().livesNotRecorded()
                .kill(Players.DANA, Players.EVE).build(), Players.EVE);
        NavigableMap<Long, List<SplitCases.StoredCase>> byDeath = SplitCases.byDeath(List.of(alices, bobs, strangers));
        Assertions.assertThat(SplitCases.neighbours(bobs, byDeath, RULE.windowMs())).containsExactly(alices);
        Assertions.assertThat(SplitCases.neighbours(alices, byDeath, RULE.windowMs())).isEmpty();
    }
}
