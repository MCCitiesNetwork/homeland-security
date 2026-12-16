package com.minecraftcitiesnetwork.homelandsecurity.scene;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;


/**
 * The shapes below are the collision boxes the server reports for each block, local to the block.
 */
class BlockShapesTest {

    private static final List<BoundingBox> FULL_BLOCK = List.of(new BoundingBox(0, 0, 0, 1, 1, 1));
    private static final List<BoundingBox> DIRT_PATH = List.of(new BoundingBox(0, 0, 0, 1, 0.9375, 1));
    private static final List<BoundingBox> BOTTOM_SLAB = List.of(new BoundingBox(0, 0, 0, 1, 0.5, 1));
    private static final List<BoundingBox> FENCE_IN_A_LINE = List.of(
            new BoundingBox(0.375, 0, 0.375, 0.625, 1.5, 0.625),
            new BoundingBox(0.375, 0, 0, 0.625, 1.5, 0.375),
            new BoundingBox(0.375, 0, 0.625, 0.625, 1.5, 1)
    );
    private static final List<BoundingBox> GLASS_PANE_POST = List.of(
            new BoundingBox(0.4375, 0, 0.4375, 0.5625, 1, 0.5625));
    private static final List<BoundingBox> STAIRS = List.of(
            new BoundingBox(0, 0, 0, 1, 0.5, 1),
            new BoundingBox(0, 0.5, 0.5, 1, 1, 1)
    );

    @Test
    @DisplayName("a clue can be buried in a full cube")
    void aFullCubeFillsItsBlock() {
        Assertions.assertThat(BlockShapes.fillsBlock(FULL_BLOCK)).isTrue();
    }

    @Test
    @DisplayName("a clue is never buried in a fence, a pane, stairs, a slab or a dirt path")
    void anythingLessThanAFullCubeDoesNot() {
        Assertions.assertThat(BlockShapes.fillsBlock(FENCE_IN_A_LINE)).isFalse();
        Assertions.assertThat(BlockShapes.fillsBlock(GLASS_PANE_POST)).isFalse();
        Assertions.assertThat(BlockShapes.fillsBlock(STAIRS)).isFalse();
        Assertions.assertThat(BlockShapes.fillsBlock(BOTTOM_SLAB)).isFalse();
        Assertions.assertThat(BlockShapes.fillsBlock(DIRT_PATH)).isFalse();
        Assertions.assertThat(BlockShapes.fillsBlock(List.of())).isFalse();
    }

    @Test
    @DisplayName("a player stands on top of the tallest box")
    void topHeightIsTheTallestBox() {
        Assertions.assertThat(BlockShapes.topHeight(FULL_BLOCK)).isEqualTo(1);
        Assertions.assertThat(BlockShapes.topHeight(BOTTOM_SLAB)).isEqualTo(0.5);
        Assertions.assertThat(BlockShapes.topHeight(FENCE_IN_A_LINE)).isEqualTo(1.5);
        Assertions.assertThat(BlockShapes.topHeight(STAIRS)).isEqualTo(1);
    }

    @Test
    @DisplayName("a jump reaches a full block from the ground, but not a fence, nor a full block from a slab")
    void aJumpReachesAFullBlockButNotAFence() {
        // Heights measured from the base of the block the player starts on.
        double onGround = BlockShapes.topHeight(FULL_BLOCK);
        double onSlab = BlockShapes.topHeight(BOTTOM_SLAB);
        double onBlockOneUp = 1 + BlockShapes.topHeight(FULL_BLOCK);
        double onFenceOneUp = 1 + BlockShapes.topHeight(FENCE_IN_A_LINE);

        Assertions.assertThat(onBlockOneUp - onGround).isLessThanOrEqualTo(BlockShapes.MAX_STEP_UP);
        Assertions.assertThat(onFenceOneUp - onGround).isGreaterThan(BlockShapes.MAX_STEP_UP);
        Assertions.assertThat(onBlockOneUp - onSlab).isGreaterThan(BlockShapes.MAX_STEP_UP);
    }
}
