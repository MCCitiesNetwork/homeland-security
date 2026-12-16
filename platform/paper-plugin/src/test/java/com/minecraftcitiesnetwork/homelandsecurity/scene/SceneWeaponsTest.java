package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/** Which attacks arm which kind of clue at a crime scene. */
class SceneWeaponsTest {

    @Test
    @DisplayName("a shot is a weapon attack by type, and still not a melee weapon at the scene")
    void aShotIsNotLaidAsAMeleeWeapon() {
        FightDto shooting = Fights.fight().shot(Players.ALICE, Players.BOB).shot(Players.ALICE, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(MurderCrimeSceneImp.swings(CaseAttribution.attacksInvolving(shooting, Players.BOB)))
                .as("two shots and one swing")
                .singleElement()
                .isNotInstanceOf(ProjectileAttackDto.class);
    }

    @Test
    @DisplayName("a swing a shield stopped is not laid at the scene as the melee weapon")
    void aBlockedSwingIsNotLaidAsAMeleeWeapon() {
        FightDto fight = Fights.fight().blocked(Players.CARL, Players.BOB).kill(Players.ALICE, Players.BOB).build();

        Assertions.assertThat(MurderCrimeSceneImp.swings(CaseAttribution.attacksInvolving(fight, Players.BOB)))
                .as("the blocked swing and the killing blow")
                .singleElement()
                .satisfies(swing -> Assertions.assertThat(swing.attackerUniqueIdentifier()).isEqualTo(Players.ALICE));
    }
}
