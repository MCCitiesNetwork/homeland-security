package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * The column scan against scripted collision shapes and no world: partial blocks answer their
 * real surface heights, standing room is judged by what actually intrudes into the body's span,
 * and - the regression the whole class exists for - a slab floor under a partial-block ceiling is
 * rested on, never scanned past into the storey below. That scan-past is exactly how replay
 * actors used to sink under slab decks and walk beneath their own floors.
 * <p>
 * Shapes are scripted in block-local coordinates, the same way {@code Block#getCollisionShape()}
 * answers them. Coordinates are fractional, distinct and partly negative, so a floor done with a
 * cast - or a transposed argument - cannot hide.
 */
class ColumnSurfaceScanTest {

    /** localX 0.4, over a stair's low half as scripted below. */
    private static final double X_LOW_HALF = 13.4D;

    /** localX 0.8, over the same stair's high half. */
    private static final double X_HIGH_HALF = 13.8D;

    private static final double Z = -6.2D;

    private static final int BLOCK_X = 13;
    private static final int BLOCK_Z = -7;

    private static final int MIN_CELL_Y = -64;
    private static final int MAX_CELL_Y = 319;

    private static final ReplayActorPhysicsSettings PHYSICS = ActorPhysicsFixture.defaults();

    /** Scripted block-local collision boxes per cell; everything unscripted collides with nothing. */
    private static final class ScriptedShapes implements ColumnSurfaceScan.BlockShapeProbe {

        private final @NotNull Map<String, List<BoundingBox>> boxesByCell = new HashMap<>();

        private void fullCube(int blockX, int blockY, int blockZ) {
            put(blockX, blockY, blockZ, new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        }

        private void bottomSlab(int blockX, int blockY, int blockZ) {
            put(blockX, blockY, blockZ, new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D));
        }

        private void topSlab(int blockX, int blockY, int blockZ) {
            put(blockX, blockY, blockZ, new BoundingBox(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D));
        }

        private void carpet(int blockX, int blockY, int blockZ) {
            put(blockX, blockY, blockZ, new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 0.0625D, 1.0D));
        }

        /** A bottom stair: full-footprint base, with the high step on the +X half. */
        private void stairHighTowardsPositiveX(int blockX, int blockY, int blockZ) {
            boxesByCell.put(key(blockX, blockY, blockZ), List.of(
                    new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D),
                    new BoundingBox(0.5D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D)));
        }

        /** A fence: its collision rises half a block past its own cell, vanilla's 1.5. */
        private void fence(int blockX, int blockY, int blockZ) {
            put(blockX, blockY, blockZ, new BoundingBox(0.0D, 0.0D, 0.0D, 1.0D, 1.5D, 1.0D));
        }

        private void put(int blockX, int blockY, int blockZ, @NotNull BoundingBox box) {
            boxesByCell.put(key(blockX, blockY, blockZ), List.of(box));
        }

        @Override
        public @NotNull List<BoundingBox> collisionBoxesAt(int blockX, int blockY, int blockZ) {
            return boxesByCell.getOrDefault(key(blockX, blockY, blockZ), List.of());
        }

        private static @NotNull String key(int blockX, int blockY, int blockZ) {
            return blockX + "," + blockY + "," + blockZ;
        }
    }

    private static @NotNull OptionalDouble resting(double x, double fromY, @NotNull ScriptedShapes shapes) {
        return ColumnSurfaceScan.restingSurface(x, fromY, Z, PHYSICS, MIN_CELL_Y, MAX_CELL_Y, shapes);
    }

    private static @NotNull OptionalDouble spawnSurface(double x, double poseY, @NotNull ScriptedShapes shapes) {
        return ColumnSurfaceScan.lowestSurfaceAtOrAbove(x, poseY, Z, PHYSICS, MIN_CELL_Y, MAX_CELL_Y, shapes);
    }

    @Test
    void bottomSlabIsRestedOnAtItsHalfBlockTop() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 63, BLOCK_Z);
        shapes.bottomSlab(BLOCK_X, 64, BLOCK_Z);

        // Standing on it, and stepping onto it from the level ground beside it: 64.5, never 64
        // and never 65.
        Assertions.assertThat(resting(X_LOW_HALF, 64.5D, shapes)).hasValue(64.5D);
        Assertions.assertThat(resting(X_LOW_HALF, 64.0D, shapes)).hasValue(64.5D);
    }

    @Test
    void carpetIsRestedOnJustAboveTheFloor() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 64, BLOCK_Z);
        shapes.carpet(BLOCK_X, 65, BLOCK_Z);

        // A carpet is honest footing a sixteenth above the floor - not a wall, and not something
        // to resolve the ground underneath of.
        Assertions.assertThat(resting(X_LOW_HALF, 65.0D, shapes)).hasValue(65.0625D);
    }

    @Test
    void freshSnowWithoutCollisionIsWalkedThroughToTheFloor() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 64, BLOCK_Z);
        // A single snow layer has no collision boxes at all - scripting nothing IS the snow.

        Assertions.assertThat(resting(X_LOW_HALF, 65.0D, shapes)).hasValue(65.0D);
    }

    @Test
    void stairPartsAnswerTheirOwnHeights() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 63, BLOCK_Z);
        shapes.stairHighTowardsPositiveX(BLOCK_X, 64, BLOCK_Z);

        // A player stands at 64.5 on the low half and 65.0 on the high half; the point sample
        // answers the half the actor is actually over.
        Assertions.assertThat(resting(X_LOW_HALF, 64.5D, shapes)).hasValue(64.5D);
        Assertions.assertThat(resting(X_HIGH_HALF, 65.0D, shapes)).hasValue(65.0D);
    }

    @Test
    void fenceAnswersItsFullCollisionHeight() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 63, BLOCK_Z);
        shapes.fence(BLOCK_X, 64, BLOCK_Z);

        // The fence's real top is a block and a half up - the outline shape's 1.0 is what used
        // to stand actors inside it. Whether 1.5 is climbable is the resolver's policy, not ours.
        Assertions.assertThat(resting(X_LOW_HALF, 64.0D, shapes)).hasValue(65.5D);
    }

    @Test
    void slabFloorUnderAPartialCeilingIsNotScannedPast() {
        ScriptedShapes shapes = new ScriptedShapes();
        // A deck: slab floor at 64 over open air, ground far below, and a top-slab ceiling at 66
        // leaving exactly two blocks of clearance over the deck surface - a build players walk
        // happily.
        shapes.fullCube(BLOCK_X, 59, BLOCK_Z);
        shapes.bottomSlab(BLOCK_X, 64, BLOCK_Z);
        shapes.topSlab(BLOCK_X, 66, BLOCK_Z);

        // The regression: whole-block flags called this column unstandable and the scan tunnelled
        // to the ground at 60, walking the actor beneath its own deck.
        Assertions.assertThat(resting(X_LOW_HALF, 64.5D, shapes)).hasValue(64.5D);
        // Stepping up onto the deck reads the same surface - the ceiling clears the body's span.
        Assertions.assertThat(resting(X_LOW_HALF, 64.0D, shapes)).hasValue(64.5D);
    }

    @Test
    void aSurfaceUnderfootIsRestedOnEvenWithoutStandingRoom() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 59, BLOCK_Z);
        shapes.bottomSlab(BLOCK_X, 64, BLOCK_Z);
        shapes.fullCube(BLOCK_X, 66, BLOCK_Z);

        // The ceiling is genuinely too low here - but the body already stands on the slab, and
        // resting squeezed is honest where dropping it through the floor is not.
        Assertions.assertThat(resting(X_LOW_HALF, 64.5D, shapes)).hasValue(64.5D);
    }

    @Test
    void aRoofAboveTheProbeWindowIsNeverFooting() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 63, BLOCK_Z);
        shapes.fullCube(BLOCK_X, 67, BLOCK_Z);

        // The roof's top at 68 is far outside the step window over feet at 64: the actor walks
        // under it on the ground, and is never teleported onto the roof.
        Assertions.assertThat(resting(X_LOW_HALF, 64.0D, shapes)).hasValue(64.0D);
    }

    @Test
    void voidAnswersEmptyAndTheResolverFalls() {
        ScriptedShapes shapes = new ScriptedShapes();

        Assertions.assertThat(resting(X_LOW_HALF, 64.0D, shapes)).isEmpty();
    }

    @Test
    void spawnGroundingFindsTheFloorNotTheBasement() {
        ScriptedShapes shapes = new ScriptedShapes();
        // A building: basement floor far below, slab storey floor right under the recorded pose.
        shapes.fullCube(BLOCK_X, 60, BLOCK_Z);
        shapes.bottomSlab(BLOCK_X, 70, BLOCK_Z);

        // The pose reconstructed slightly inside the storey floor grounds on that floor's own
        // surface, never down the hollow into the basement.
        Assertions.assertThat(spawnSurface(X_LOW_HALF, 70.2D, shapes)).hasValue(70.5D);
    }

    @Test
    void spawnGroundingStandsOnTheFloorDirectlyUnderfoot() {
        ScriptedShapes shapes = new ScriptedShapes();
        shapes.fullCube(BLOCK_X, 63, BLOCK_Z);

        // Ordinary open ground: the first candidate is the floor whose top is the pose's own
        // level, exactly like standing still.
        Assertions.assertThat(spawnSurface(X_LOW_HALF, 64.9D, shapes)).hasValue(64.0D);
        // And a pose floating in open air matches nothing - the caller's fallback decides.
        Assertions.assertThat(spawnSurface(X_LOW_HALF, 70.4D, shapes)).isEmpty();
    }
}
