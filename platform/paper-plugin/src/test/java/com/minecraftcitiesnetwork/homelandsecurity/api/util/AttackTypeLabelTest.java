package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/**
 * Staff read what kind of attack a row is from display-config.yml, never from a class name. Each
 * attack is built as production records it, since the kind is told apart by the record's type and
 * by whether it holds a weapon.
 */
class AttackTypeLabelTest {

    private static final Map<AttackType, String> LABELS = Map.of(
            AttackType.MELEE, "Weapon blow",
            AttackType.PROJECTILE, "Projectile",
            AttackType.UNARMED, "Bare hands",
            AttackType.BITE, "A pet's bite",
            AttackType.EXPLOSIVE, "Set off by a player",
            AttackType.ANONYMOUS_MELEE, "Unknown blow",
            AttackType.ANONYMOUS_PROJECTILE, "Unknown projectile");

    @AfterEach
    void clear() {
        DisplayValues.configureAttackTypes(Map.of(), "");
    }

    @Test
    @DisplayName("each kind of attack reads as its own configured label")
    void eachKindReadsAsItsLabel() {
        DisplayValues.configureAttackTypes(LABELS, "A creature");
        Fights fights = Fights.fight()
                .melee(Players.ALICE, Players.BOB)
                .shot(Players.ALICE, Players.BOB)
                .punch(Players.ALICE, Players.BOB)
                .petBite(Players.CARL, Players.ALICE, Players.BOB, 2.0)
                .blastFor(Players.ALICE, Players.BOB, 3.0)
                .mobHit(Players.BOB, "ZOMBIE")
                .fall(Players.BOB, 1.0)
                .hazard(Players.ALICE, Players.BOB, Hazard.LAVA, 2.0);
        fights.raw(AnonymousProjectileAttackDto.of(TimestampDto.of(fights.nextTimestampMs()), Players.BOB, fights.pen(),
                true, 1.0, false, new byte[0], Fights.arrowBytes(), 10.0, 0.0, 0.0));

        List<String> labels = fights.build().attacks().stream().map(DisplayValues::attackType).toList();

        Assertions.assertThat(labels).containsExactlyInAnyOrder(
                "Weapon blow", "Projectile", "Bare hands", "A pet's bite", "Set off by a player", "A creature",
                "Unknown blow", "Lava", "Unknown projectile");
    }

    @Test
    @DisplayName("a missing label reads as words, never as a class name")
    void missingLabel() {
        AttackDto blow = Fights.fight().melee(Players.ALICE, Players.BOB).build().attacks().iterator().next();
        AttackDto zombie = Fights.fight().mobHit(Players.BOB, "ZOMBIE").build().attacks().iterator().next();

        Assertions.assertThat(DisplayValues.attackType(blow)).isEqualTo("Melee");
        Assertions.assertThat(DisplayValues.attackType(zombie)).isEqualTo("Creature");
    }

    @Test
    @DisplayName("a kind told apart elsewhere, such as a gun, reads as its own label")
    void kindByName() {
        DisplayValues.configureAttackTypes(Map.of(AttackType.FIREARM, "Firearm"), "");

        Assertions.assertThat(DisplayValues.attackType(AttackType.FIREARM)).isEqualTo("Firearm");
    }
}
