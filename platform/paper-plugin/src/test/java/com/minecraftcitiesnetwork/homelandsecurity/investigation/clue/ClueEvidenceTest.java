package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueCollector.EvidenceItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/**
 * What a killing leaves to investigate. A case with no item clue is refused, so a killing made with
 * no item - bare hands, a pet, TNT - has to leave evidence of its own.
 */
class ClueEvidenceTest {

    private static final UUID REX = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");

    @Test
    @DisplayName("a killing with bare hands leaves one unarmed clue, however many punches landed")
    void bareHandsLeaveEvidence() {
        FightDto fight = Fights.fight().punch(Players.ALICE, Players.BOB).punch(Players.ALICE, Players.BOB).punch(Players.ALICE, Players.BOB).build();

        List<EvidenceItem> evidence = taken(fight, Players.BOB);

        Assertions.assertThat(evidence).hasSize(1);
        Assertions.assertThat(evidence.getFirst().owner()).isEqualTo(Players.ALICE);
        Assertions.assertThat(evidence.getFirst().attackType()).isEqualTo(AttackType.UNARMED);
        Assertions.assertThat(evidence.getFirst().itemBytes()).isEmpty();
    }

    @Test
    @DisplayName("each player who punched leaves their own")
    void eachPuncherLeavesTheirOwn() {
        FightDto fight = Fights.fight().punch(Players.ALICE, Players.BOB).punch(Players.CARL, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .extracting(EvidenceItem::owner).containsExactly(Players.ALICE, Players.CARL);
    }

    @Test
    @DisplayName("a pet's bites leave one clue, and it is the owner's")
    void aPetsBitesAreItsOwners() {
        FightDto fight = Fights.fight().petBite(REX, Players.ALICE, Players.BOB, 4.0).petKill(REX, Players.ALICE, Players.BOB, 4.0).build();

        List<EvidenceItem> evidence = taken(fight, Players.BOB);

        Assertions.assertThat(evidence).hasSize(1);
        Assertions.assertThat(evidence.getFirst().owner()).as("not the wolf, which no detective can match").isEqualTo(Players.ALICE);
        Assertions.assertThat(evidence.getFirst().attackType()).isEqualTo(AttackType.BITE);
    }

    @Test
    @DisplayName("TNT somebody lit leaves one clue for its lighter, with no item made up for it")
    void aBlastLeavesEvidence() {
        FightDto fight = Fights.fight().blastFor(Players.ALICE, Players.BOB, 6.0).blastKillFor(Players.ALICE, Players.BOB, 9.0).build();

        List<EvidenceItem> evidence = taken(fight, Players.BOB);

        Assertions.assertThat(evidence).hasSize(1);
        Assertions.assertThat(evidence.getFirst().owner()).isEqualTo(Players.ALICE);
        Assertions.assertThat(evidence.getFirst().attackType()).isEqualTo(AttackType.EXPLOSIVE);
        Assertions.assertThat(evidence.getFirst().itemBytes()).isEmpty();
    }

    @Test
    @DisplayName("a creature's hit and a fall leave nothing: nobody answers for them")
    void theWorldLeavesNothing() {
        FightDto fight = Fights.fight().mobHit(Players.BOB, "ZOMBIE").fallKill(Players.BOB, 12.0).build();

        Assertions.assertThat(taken(fight, Players.BOB)).isEmpty();
    }

    @Test
    @DisplayName("the killer's weapon comes first, and each player leaves one before anybody leaves a second")
    void everyAttackerIsRepresentedBeforeAnybodyIsTwice() {
        FightDto fight = Fights.fight()
                .melee(Players.ALICE, Players.BOB).melee(Players.ALICE, Players.BOB)
                .melee(Players.ALICE, Players.BOB).melee(Players.ALICE, Players.BOB)
                .kill(Players.CARL, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .as("a scene takes its clues from the front, and four swings of one sword used to fill it")
                .extracting(EvidenceItem::owner)
                .containsExactly(Players.CARL, Players.ALICE, Players.ALICE, Players.ALICE, Players.ALICE);
    }

    @Test
    @DisplayName("Thorns leaves nothing: its wearer swung nothing")
    void thornsLeavesNothing() {
        FightDto fight = Fights.fight().punch(Players.ALICE, Players.BOB).thornsFor(Players.BOB, Players.ALICE, 2.0).build();

        Assertions.assertThat(taken(fight, Players.ALICE))
                .extracting(EvidenceItem::attackType).containsExactly(AttackType.UNARMED);
    }

    // ---- blows that landed come first; a miss speaks only for somebody who landed nothing ----

    @Test
    @DisplayName("a blocked swing leaves nothing from a player whose blows landed")
    void aBlockedSwingOfSomebodyWhoLandedLeavesNothing() {
        FightDto fight = Fights.fight().blocked(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .extracting(EvidenceItem::owner).containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("a missed arrow leaves the bow and the arrow of an archer who landed nothing, after every blow that landed")
    void aMissSpeaksForSomebodyWhoLandedNothing() {
        FightDto fight = Fights.fight()
                .miss(Players.CARL, Players.BOB)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.ALICE, Players.BOB)
                .build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .extracting(EvidenceItem::owner)
                .containsExactly(Players.ALICE, Players.DANA, Players.CARL, Players.CARL);
    }

    @Test
    @DisplayName("an archer whose arrow landed leaves that arrow, not the one that missed")
    void aLandedShotOutweighsAMiss() {
        FightDto fight = Fights.fight().miss(Players.CARL, Players.BOB).shot(Players.CARL, Players.BOB)
                .kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .extracting(EvidenceItem::owner).containsExactly(Players.ALICE, Players.CARL, Players.CARL);
    }

    @Test
    @DisplayName("fished off a ledge: the landing leaves nothing, so the rod that pulled them is the launcher's evidence")
    void theRodOfALaunchIsStillEvidence() {
        // Without it the case has no item clue, and opens no case at all.
        FightDto fight = Fights.fight().pull(Players.CARL, Players.BOB).hazardKill(Players.CARL, Players.BOB, Hazard.FALL, 18.0).build();

        List<EvidenceItem> evidence = taken(fight, Players.BOB);

        Assertions.assertThat(evidence).singleElement().satisfies(rod -> {
            Assertions.assertThat(rod.owner()).isEqualTo(Players.CARL);
            Assertions.assertThat(rod.itemBytes()).isEqualTo(Fights.rodBytes());
        });
    }

    @Test
    @DisplayName("a weapon still leaves itself, one for each swing")
    void aWeaponLeavesItself() {
        FightDto fight = Fights.fight().melee(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB))
                .extracting(EvidenceItem::attackType).containsExactly(AttackType.MELEE, AttackType.MELEE);
    }

    // ---- the killer's turn first, and only what becomes a clue ----

    @Test
    @DisplayName("fished off a ledge beside two swordsmen: the killer's rod comes first, so a full scene keeps it")
    void theKillersMissComesFirstWhenTheirLandedBlowsLeftNothing() {
        FightDto fight = Fights.fight()
                .melee(Players.BOB, Players.ALICE).melee(Players.BOB, Players.ALICE)
                .melee(Players.CARL, Players.ALICE).melee(Players.CARL, Players.ALICE)
                .pull(Players.DANA, Players.ALICE)
                .hazardKill(Players.DANA, Players.ALICE, Hazard.FALL, 18.0)
                .build();

        List<EvidenceItem> taken = taken(fight, Players.ALICE);

        Assertions.assertThat(taken).extracting(EvidenceItem::owner)
                .containsExactly(Players.DANA, Players.BOB, Players.CARL, Players.BOB, Players.CARL);
        Assertions.assertThat(taken.subList(0, 4)).as("a scene of four").anySatisfy(rod -> {
            Assertions.assertThat(rod.owner()).isEqualTo(Players.DANA);
            Assertions.assertThat(rod.itemBytes()).isEqualTo(Fights.rodBytes());
        });
    }

    @Test
    @DisplayName("the misses of somebody else still come after every landed blow, the killer's turn first")
    void othersMissesComeLast() {
        FightDto fight = Fights.fight()
                .miss(Players.CARL, Players.ALICE)
                .melee(Players.BOB, Players.ALICE).melee(Players.BOB, Players.ALICE)
                .pull(Players.DANA, Players.ALICE)
                .hazardKill(Players.DANA, Players.ALICE, Hazard.FALL, 18.0)
                .build();

        Assertions.assertThat(taken(fight, Players.ALICE)).extracting(EvidenceItem::owner)
                .containsExactly(Players.DANA, Players.BOB, Players.BOB, Players.CARL, Players.CARL);
    }

    @Test
    @DisplayName("a landed blow whose item becomes no clue leaves nothing, so that player's miss still speaks for them")
    void aLandedItemThatBecomesNoClueLeavesNothing() {
        // Alice's sword is one no driven clue takes; her arrow that went wide is all that is left of her.
        FightDto fight = Fights.fight().miss(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        List<EvidenceItem> taken = ClueCollector.collectEvidenceFromFight(fight, Players.BOB)
                .ordered(item -> !Arrays.equals(item.itemBytes(), Fights.swordBytes()));

        Assertions.assertThat(taken).as("the bow and the arrow").hasSize(2).allSatisfy(item -> {
            Assertions.assertThat(item.owner()).isEqualTo(Players.ALICE);
            Assertions.assertThat(item.attackType()).isEqualTo(AttackType.PROJECTILE);
        });
    }

    @Test
    @DisplayName("an arrow written with no shooter leaves the bow and the arrow of whoever answers for it, not explosives")
    void aShotWithNoShooterLeavesTheBowAndTheArrow() {
        FightDto fight = Fights.fight().anonymousShotFor(Players.ALICE, Players.BOB).kill(Players.CARL, Players.BOB).build();

        Assertions.assertThat(taken(fight, Players.BOB)).filteredOn(item -> item.owner().equals(Players.ALICE))
                .extracting(EvidenceItem::attackType, item -> item.itemBytes().length > 0)
                .containsExactly(Assertions.tuple(AttackType.PROJECTILE, true), Assertions.tuple(AttackType.PROJECTILE, true));
    }

    /** The evidence in the order a scene takes it, every piece of it becoming a clue. */
    private static List<EvidenceItem> taken(FightDto fight, UUID victim) {
        return ClueCollector.collectEvidenceFromFight(fight, victim).ordered(_ -> true);
    }

    @Test
    @DisplayName("a piece of evidence holds its own copy of its item, and two alike are equal")
    void evidenceHoldsItsOwnBytes() {
        byte[] sword = {1, 2, 3};
        EvidenceItem evidence = new EvidenceItem(Players.ALICE, sword, AttackType.MELEE);
        sword[0] = 99;
        evidence.itemBytes()[1] = 99;

        Assertions.assertThat(evidence.itemBytes()).containsExactly(1, 2, 3);
        Assertions.assertThat(evidence).isEqualTo(new EvidenceItem(Players.ALICE, new byte[] {1, 2, 3}, AttackType.MELEE))
                .hasSameHashCodeAs(new EvidenceItem(Players.ALICE, new byte[] {1, 2, 3}, AttackType.MELEE));
    }
}
