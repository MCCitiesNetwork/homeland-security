package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Which damage counts as a hazard somebody can be knocked into. Whatever is not one can never be
 * charged to a player, so a wrong entry here either blames somebody for a death nobody caused or
 * lets a launch go unanswered.
 */
class HazardTest {

    @ParameterizedTest
    @CsvSource({
            "fall, FALL",
            "stalagmite, FALL",
            "out_of_world, VOID",
            "lava, LAVA",
            "in_fire, FIRE",
            "on_fire, FIRE",
            "campfire, FIRE",
            "hot_floor, FIRE",
            "cactus, CACTUS",
            "sweet_berry_bush, BERRY_BUSH",
            "in_wall, SUFFOCATION",
            "drown, DROWNING",
            "freeze, FREEZING",
            "fly_into_wall, IMPACT",
    })
    void aDamageTypeReadsAsItsHazard(String damageType, Hazard expected) {
        Assertions.assertThat(Hazard.ofDamageType(damageType)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "generic_kill", "generic", "out_of_border", "starve", "magic", "wither",
            "player_attack", "mob_attack", "explosion"})
    void damageNobodyIsKnockedIntoIsNotAHazard(String damageType) {
        Assertions.assertThat(Hazard.ofDamageType(damageType)).isEmpty();
    }

    @Test
    @DisplayName("landing an ender pearl is not a fall")
    void landingAnEnderPearlIsNotAFall() {
        // Its damage cause is FALL. Read off the cause, throwing a pearl a moment after being hit
        // would have been somebody knocking you off a ledge.
        Assertions.assertThat(Hazard.ofDamageType("ender_pearl")).isEmpty();
    }

    @Test
    @DisplayName("a stored hazard this version does not know still reads as a hazard")
    void anUnknownStoredHazardKeepsItsAttacker() {
        Assertions.assertThat(Hazard.ofStored("LAVA")).isEqualTo(Hazard.LAVA);
        Assertions.assertThat(Hazard.ofStored(" lava ")).isEqualTo(Hazard.LAVA);
        Assertions.assertThat(Hazard.ofStored("QUICKSAND")).isEqualTo(Hazard.UNKNOWN);
    }
}
