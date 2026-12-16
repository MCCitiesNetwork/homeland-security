package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;


/** Yaw to compass point, in Minecraft's convention: 0 is south and it runs clockwise. */
class ShotDirectionsTest {

    @Test
    void theFourCardinalPointsFollowMinecraftsYaw() {
        Assertions.assertThat(ShotDirections.label(0.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("S");
        Assertions.assertThat(ShotDirections.label(90.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("W");
        Assertions.assertThat(ShotDirections.label(180.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("N");
        Assertions.assertThat(ShotDirections.label(-90.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("E");
        Assertions.assertThat(ShotDirections.label(270.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("E");
    }

    @Test
    void anythingInBetweenRoundsToTheNearestPoint() {
        Assertions.assertThat(ShotDirections.label(45.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("SW");
        Assertions.assertThat(ShotDirections.label(20.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("S");
        Assertions.assertThat(ShotDirections.label(25.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("SW");
        Assertions.assertThat(ShotDirections.label(359.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("S");
        Assertions.assertThat(ShotDirections.label(-179.0D, ShotDirections.DEFAULT_POINTS)).isEqualTo("N");
    }

    @Test
    @DisplayName("the server's own labels are used when there are eight of them, and refused otherwise")
    void configuredLabelsAreUsedOnlyWhenComplete() {
        List<String> spelled = List.of("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west");
        Assertions.assertThat(ShotDirections.label(180.0D, spelled)).isEqualTo("north");
        Assertions.assertThat(ShotDirections.label(180.0D, List.of("N", "S"))).isEqualTo("N");
    }
}
