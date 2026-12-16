package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * The expected numbers are worked by hand from the 1.21.8 client's BrushableBlockRenderer: a base
 * of (0.5, 0, 0.5), the brushed axis set to its face constant plus or minus stage / 10 * 0.75, and
 * the whole pose lifted by 0.5.
 */
class BrushPoseTest {

    private static final double TOLERANCE = 1.0E-9;

    @Test
    @DisplayName("brushed from above, the item rises out of the top face stage by stage")
    void brushedFromAboveTheItemRises() {
        assertVector(BrushPose.offset(BlockFace.UP, 1), 0.5, 0.825, 0.5);
        assertVector(BrushPose.offset(BlockFace.UP, 2), 0.5, 0.9, 0.5);
        assertVector(BrushPose.offset(BlockFace.UP, 3), 0.5, 0.975, 0.5);
    }

    @Test
    @DisplayName("brushed from a side, the item comes out of that side")
    void brushedFromASideTheItemComesOutOfIt() {
        assertVector(BrushPose.offset(BlockFace.EAST, 3), 0.955, 0.5, 0.5);
        assertVector(BrushPose.offset(BlockFace.WEST, 3), 0.025, 0.5, 0.5);
        assertVector(BrushPose.offset(BlockFace.SOUTH, 2), 0.5, 0.5, 0.88);
        assertVector(BrushPose.offset(BlockFace.NORTH, 2), 0.5, 0.5, 0.1);
        assertVector(BrushPose.offset(BlockFace.DOWN, 1), 0.5, 0.195, 0.5);
    }

    @Test
    @DisplayName("before the first stroke the item is still inside the block")
    void beforeTheFirstStrokeTheItemIsInside() {
        assertVector(BrushPose.offset(BlockFace.UP, 0), 0.5, 0.75, 0.5);
    }

    @Test
    @DisplayName("the item is turned a quarter further for east and west faces")
    void eastAndWestAreTurnedFurther() {
        Assertions.assertThat(BrushPose.yawDegrees(BlockFace.UP)).isEqualTo(86f);
        Assertions.assertThat(BrushPose.yawDegrees(BlockFace.NORTH)).isEqualTo(86f);
        Assertions.assertThat(BrushPose.yawDegrees(BlockFace.EAST)).isEqualTo(176f);
        Assertions.assertThat(BrushPose.yawDegrees(BlockFace.WEST)).isEqualTo(176f);
    }

    private static void assertVector(Vector actual, double x, double y, double z) {
        Assertions.assertThat(actual.getX()).isCloseTo(x, Assertions.within(TOLERANCE));
        Assertions.assertThat(actual.getY()).isCloseTo(y, Assertions.within(TOLERANCE));
        Assertions.assertThat(actual.getZ()).isCloseTo(z, Assertions.within(TOLERANCE));
    }
}
