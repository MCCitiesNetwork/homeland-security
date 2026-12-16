package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.assertj.core.api.Assertions;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * The wall guard's pure decision, driven by a scripted block column and no world: a collidable
 * destination holds, a rise the actor can auto-step - a slab, a carpet - passes as the step it
 * is, a head-height collision holds too, and a column the probe cannot read lets the move
 * through.
 * <p>
 * Every call passes the shipped auto-step allowance, exactly as production hands the config's
 * hop threshold over: below it a rise is footing the vertical resolver will climb, above it a
 * wall.
 * <p>
 * Coordinates are deliberately fractional, distinct and partly negative, so a floor done with a
 * cast instead of {@code Math.floor} - or a transposed argument - cannot hide.
 */
class ActorWallGuardTest {

    private static final double X = 13.4D;
    private static final double Z = -6.2D;

    private static final int BLOCK_X = 13;
    private static final int BLOCK_Z = -7;

    /** The shipped auto-step height: how high a rise may be before it stops being a step. */
    private static final double STEP_ALLOWANCE = ActorPhysicsFixture.HOP_THRESHOLD_BLOCKS;

    /** A probe answering scripted collision tops; everything unscripted is passable. */
    private static final class ScriptedBlocks implements ActorWallGuard.BlockCollisionProbe {

        private final @NotNull Map<String, Double> collisionTops = new HashMap<>();

        private void fullCube(int blockX, int blockY, int blockZ) {
            collisionTops.put(key(blockX, blockY, blockZ), blockY + 1.0D);
        }

        private void bottomSlab(int blockX, int blockY, int blockZ) {
            collisionTops.put(key(blockX, blockY, blockZ), blockY + 0.5D);
        }

        private void carpet(int blockX, int blockY, int blockZ) {
            collisionTops.put(key(blockX, blockY, blockZ), blockY + 0.0625D);
        }

        /** A fence or wall: its collision rises half a block past its own cell. */
        private void fence(int blockX, int blockY, int blockZ) {
            collisionTops.put(key(blockX, blockY, blockZ), blockY + 1.5D);
        }

        @Override
        public @NotNull OptionalDouble collisionTopAt(int blockX, int blockY, int blockZ) {
            Double top = collisionTops.get(key(blockX, blockY, blockZ));
            return top == null ? OptionalDouble.empty() : OptionalDouble.of(top);
        }

        private static @NotNull String key(int blockX, int blockY, int blockZ) {
            return blockX + "," + blockY + "," + blockZ;
        }
    }

    @Test
    void fullCubeAtTheFeetBlocksTheDestination() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.fullCube(BLOCK_X, 64, BLOCK_Z);

        // Feet at 64.0 inside a full cube spanning 64..65: a whole block's rise is far beyond the
        // auto-step, so the pose walked into a wall.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isTrue();
        // Fractional feet inside the same cube are just as inside it: 0.7 of rise is over the step.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.3D, Z, STEP_ALLOWANCE, blocks)).isTrue();
    }

    @Test
    void slabUnderFractionalFeetPasses() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.bottomSlab(BLOCK_X, 64, BLOCK_Z);

        // Standing on a bottom slab is feet 64.5 with floor(64.5) == 64 - the slab's own block.
        // Its collision top does not rise above the feet, so it is footing, not a wall.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.5D, Z, STEP_ALLOWANCE, blocks)).isFalse();
        // A hop's overshoot above the same slab is clear of it too.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.8D, Z, STEP_ALLOWANCE, blocks)).isFalse();
        // Feet partway down the slab's half-block are a lerp about to be lifted onto it by the
        // vertical resolver - a rise inside the auto-step is a step, never a wall.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.2D, Z, STEP_ALLOWANCE, blocks)).isFalse();
    }

    @Test
    void steppingOntoASlabFromTheGroundIsAStepNotAWall() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.bottomSlab(BLOCK_X, 64, BLOCK_Z);

        // Walking from level ground straight at a slab: the half-block rise is exactly what a
        // player auto-steps. Calling it a wall was how actors held at slab paths as if fenced.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isFalse();
    }

    @Test
    void carpetAtTheFeetIsAStepNotAWall() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.carpet(BLOCK_X, 64, BLOCK_Z);

        // A carpet rises a sixteenth of a block. An actor must walk onto a carpeted floor, not
        // freeze at its edge.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isFalse();
    }

    @Test
    void fenceHeightCollisionRemainsAWall() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.fence(BLOCK_X, 64, BLOCK_Z);

        // A fence collides a block and a half above its base - far past any step. It stays a
        // wall; whether the actor may climb over it is the climb policy's decision, not this one.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isTrue();
        // And feet level with its visible top are still inside its real collision.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.8D, Z, STEP_ALLOWANCE, blocks)).isTrue();
    }

    @Test
    void headBlockCollisionBlocksTheDestination() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.fullCube(BLOCK_X, 65, BLOCK_Z);

        // Feet block 64 is clear, but the body spans into block 65: still inside a wall.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isTrue();
    }

    @Test
    void slabAtHeadHeightBlocksTheDestination() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.bottomSlab(BLOCK_X, 65, BLOCK_Z);

        // The head block needs no step allowance: the body always overlaps where that block
        // begins, so even a bottom slab there is a genuine overlap.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isTrue();
    }

    @Test
    void standingOnAFullCubeTopPasses() {
        ScriptedBlocks blocks = new ScriptedBlocks();
        blocks.fullCube(BLOCK_X, 63, BLOCK_Z);

        // Ordinary standing: the footing is below the feet block and is never read as a wall.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isFalse();
    }

    @Test
    void unreadableColumnLetsTheMoveThrough() {
        ScriptedBlocks blocks = new ScriptedBlocks();

        // An unloaded chunk answers empty for every block: the guard must let the move through
        // rather than hold an actor hostage to world it refuses to page in.
        Assertions.assertThat(ActorWallGuard.destinationBlocked(X, 64.0D, Z, STEP_ALLOWANCE, blocks)).isFalse();
    }
}
