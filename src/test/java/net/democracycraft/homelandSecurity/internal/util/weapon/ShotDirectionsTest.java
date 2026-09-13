package net.democracycraft.homelandSecurity.internal.util.weapon;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Yaw to compass point, in Minecraft's convention: 0 is south and it runs clockwise. */
class ShotDirectionsTest {

    @Test
    void theFourCardinalPointsFollowMinecraftsYaw() {
        assertThat(ShotDirections.label(0.0D, null)).isEqualTo("S");
        assertThat(ShotDirections.label(90.0D, null)).isEqualTo("W");
        assertThat(ShotDirections.label(180.0D, null)).isEqualTo("N");
        assertThat(ShotDirections.label(-90.0D, null)).isEqualTo("E");
        assertThat(ShotDirections.label(270.0D, null)).isEqualTo("E");
    }

    @Test
    void anythingInBetweenRoundsToTheNearestPoint() {
        assertThat(ShotDirections.label(45.0D, null)).isEqualTo("SW");
        assertThat(ShotDirections.label(20.0D, null)).isEqualTo("S");
        assertThat(ShotDirections.label(25.0D, null)).isEqualTo("SW");
        assertThat(ShotDirections.label(359.0D, null)).isEqualTo("S");
        assertThat(ShotDirections.label(-179.0D, null)).isEqualTo("N");
    }

    @Test
    @DisplayName("the server's own labels are used when there are eight of them, and refused otherwise")
    void configuredLabelsAreUsedOnlyWhenComplete() {
        List<String> spelled = List.of("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west");
        assertThat(ShotDirections.label(180.0D, spelled)).isEqualTo("north");
        assertThat(ShotDirections.label(180.0D, List.of("N", "S"))).isEqualTo("N");
    }
}
