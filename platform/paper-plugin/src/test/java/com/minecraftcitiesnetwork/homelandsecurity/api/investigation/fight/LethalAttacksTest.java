package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the life a death ended began. Blame, the case file and the evidence all read a death from
 * here, so a wrong cut reads another life's hits into a case or leaves this one's out.
 */
class LethalAttacksTest {

    @Test
    @DisplayName("a victim who never died in the fight before: every hit is part of this life")
    void noEarlierDeathKeepsEverything() {
        List<AttackDto> hits = attacks(Fights.fight()
                .melee(Players.CARL, Players.ALICE)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB));

        Assertions.assertThat(LethalAttacks.lifeEndingInDeath(hits, Players.BOB)).containsExactlyElementsOf(hits);
    }

    @Test
    @DisplayName("a victim who died earlier in the fight: the life begins after that death")
    void anEarlierDeathStartsTheLife() {
        List<AttackDto> hits = attacks(Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB));

        Assertions.assertThat(LethalAttacks.lifeEndingInDeath(hits, Players.BOB)).containsExactlyElementsOf(hits.subList(2, 4));
    }

    @Test
    @DisplayName("with several earlier deaths, only the last of them counts")
    void onlyTheLastEarlierDeathCounts() {
        List<AttackDto> hits = attacks(Fights.fight()
                .kill(Players.CARL, Players.BOB)
                .melee(Players.DANA, Players.BOB)
                .kill(Players.DANA, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB));

        Assertions.assertThat(LethalAttacks.lifeEndingInDeath(hits, Players.BOB)).containsExactlyElementsOf(hits.subList(3, 5));
    }

    @Test
    @DisplayName("somebody else's death is no boundary of this life, and a lethal hit that missed is no death")
    void onlyTheVictimsOwnLandedDeathsCount() {
        List<AttackDto> hits = attacks(Fights.fight()
                .kill(Players.CARL, Players.DANA)
                .lethalMiss(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB));

        Assertions.assertThat(LethalAttacks.lifeEndingInDeath(hits, Players.BOB)).containsExactlyElementsOf(hits);
    }

    @Test
    @DisplayName("a list that goes on past the death reads what came after as part of that life")
    void aListPastTheDeathReadsOn() {
        // Why the list must end at the death being judged: Bob's next life is still going here, and
        // it is not cut from the one before.
        List<AttackDto> hits = attacks(Fights.fight()
                .melee(Players.CARL, Players.BOB)
                .kill(Players.CARL, Players.BOB)
                .melee(Players.ALICE, Players.BOB));

        Assertions.assertThat(LethalAttacks.lifeEndingInDeath(hits, Players.BOB)).containsExactlyElementsOf(hits);
    }

    @Test
    @DisplayName("the life is a copy: a hit added to the fight afterwards is not in it")
    void theLifeIsACopy() {
        List<AttackDto> hits = new ArrayList<>(attacks(Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .kill(Players.ALICE, Players.BOB)));
        List<AttackDto> life = LethalAttacks.lifeEndingInDeath(hits, Players.BOB);

        hits.add(hits.get(0));

        Assertions.assertThat(life).hasSize(2);
        Assertions.assertThatThrownBy(() -> life.add(hits.get(0))).isInstanceOf(UnsupportedOperationException.class);
    }

    private static List<AttackDto> attacks(Fights fight) {
        return List.copyOf(fight.build().attacks());
    }
}
