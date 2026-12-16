package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.OptionalDouble;

/**
 * The column arithmetic behind the ground probes: where, at one horizontal point, a body may
 * honestly rest - read off the blocks' real collision shapes, never off whole-block material
 * flags.
 * <p>
 * The flags were how actors sank. {@code Material#isSolid()} judges a block's <em>default</em>
 * state and {@code Material#isCollidable()} is a per-type bit, so a column was standable only when
 * its feet and head cells held nothing collidable at all and its footing cell was solid - and any
 * partial block inside that whole-block window (the slab underfoot, a top-slab ceiling two above
 * it, the flight of a spiral stair overhead, a carpet, layered snow) made the column read as
 * unstandable. The scan then kept going and returned whatever standable cell it found further
 * down: the storey below a slab floor, the ground under a deck. Reading shapes instead, a bottom
 * slab is footing at {@code 64.5}, a carpet at {@code 64.0625}, each half of a stair at its own
 * height, a fence at its true {@code 1.5} - and the space over a surface is clear when no
 * collision box actually intrudes into it, however the cells are carved up.
 * <p>
 * Point-sampled at the actor's own (x, z): an actor is placed as a point, and a stair answers the
 * height of the half that point is over. Pure by construction - blocks are reached only through
 * the injected {@link BlockShapeProbe} and every number through the passed config - so unit tests
 * script a column of shapes and drive this with no server. Chunk-loadedness is the caller's
 * problem: a probe here is only ever asked about blocks the caller has verified it can read.
 */
public final class ColumnSurfaceScan {

    /**
     * Answers the collision boxes of the block at the given cell, in <em>block-local</em>
     * coordinates exactly as {@code Block#getCollisionShape()} hands them out: a full cube is
     * {@code 0..1} on every axis, a bottom slab tops out at {@code 0.5}, a fence at {@code 1.5}.
     * An empty collection is a block that collides with nothing - air, water, fresh snow.
     */
    @FunctionalInterface
    public interface BlockShapeProbe {
        @NotNull Collection<BoundingBox> collisionBoxesAt(int blockX, int blockY, int blockZ);
    }

    /** Float-noise guard: a surface this close to a boundary is on it, not past it. */
    private static final double EPSILON_BLOCKS = 1.0E-6D;

    private ColumnSurfaceScan() {
    }

    /**
     * The surface a body keyed at {@code fromY} rests on in this column: the highest collision
     * top inside the probe window that is either at-or-below the feet, or above them by a step
     * with standing room over it. Empty when the window holds nothing - void below, and the
     * caller's resolver falls.
     * <p>
     * A surface at or below the feet is answered whether or not there is standing room above it,
     * because that is where a standing or falling body physically rests - scanning past a
     * slab floor for want of head room was exactly how actors dropped into the storey below. A
     * surface <em>above</em> the feet is only ever a step onto somewhere, so that one does demand
     * the room. A top poking above the window entirely is a ceiling or a wall read from below its
     * summit, and is skipped: it is not footing and nothing here falls onto it.
     */
    public static @NotNull OptionalDouble restingSurface(
            double x,
            double fromY,
            double z,
            @NotNull ReplayActorPhysicsSettings physics,
            int minCellY,
            int maxCellY,
            @NotNull BlockShapeProbe probe
    ) {
        double windowTopY = fromY + physics.groundProbeScanAboveBlocks();
        int topCellY = Math.min((int) Math.floor(windowTopY), maxCellY);
        int bottomCellY = Math.max((int) Math.floor(fromY) - physics.groundProbeScanDepthBlocks(), minCellY);

        for (int cellY = topCellY; cellY >= bottomCellY; cellY--) {
            OptionalDouble surfaceTop = surfaceTopAt(x, cellY, z, probe);
            if (surfaceTop.isEmpty()) {
                continue;
            }
            double surface = surfaceTop.getAsDouble();
            if (surface > windowTopY) {
                continue;
            }
            if (surface <= fromY + EPSILON_BLOCKS) {
                return surfaceTop;
            }
            if (hasStandingRoomAbove(x, surface, z, physics.standingRoomHeightBlocks(), maxCellY, probe)) {
                return surfaceTop;
            }
            // A step-up candidate under a too-low ceiling: not footing, and not rested on either
            // - it is above the feet. The walkable surface may still be right below it.
        }
        return OptionalDouble.empty();
    }

    /**
     * The lowest surface with standing room at or just below the pose, searching upward from it -
     * the spawn grounding. A reconstructed position half a block inside a building must ground on
     * the storey the recorded player stood on, not in whatever hollow the column hides below, so
     * this scans up, and the caller falls back to ordinary downward grounding when it answers
     * empty.
     * <p>
     * The scan starts one cell below the pose so that the floor directly underfoot - whose top is
     * the pose's own level - is the first candidate, exactly like standing still.
     */
    public static @NotNull OptionalDouble lowestSurfaceAtOrAbove(
            double x,
            double poseY,
            double z,
            @NotNull ReplayActorPhysicsSettings physics,
            int minCellY,
            int maxCellY,
            @NotNull BlockShapeProbe probe
    ) {
        int startCellY = Math.max((int) Math.floor(poseY) - 1, minCellY);
        int topCellY = Math.min(startCellY + physics.surfaceScanUpBlocks(), maxCellY);

        for (int cellY = startCellY; cellY <= topCellY; cellY++) {
            OptionalDouble surfaceTop = surfaceTopAt(x, cellY, z, probe);
            if (surfaceTop.isEmpty()) {
                continue;
            }
            if (hasStandingRoomAbove(x, surfaceTop.getAsDouble(), z, physics.standingRoomHeightBlocks(),
                    maxCellY, probe)) {
                return surfaceTop;
            }
        }
        return OptionalDouble.empty();
    }

    /**
     * The world-space top of the collision at the sample point within one cell: the highest of
     * the cell's boxes that actually contain (x, z) horizontally. Empty when nothing collides at
     * the point - so a stair answers only the half the point is over, and the far side of a
     * fence-post cell answers nothing.
     */
    private static @NotNull OptionalDouble surfaceTopAt(
            double x,
            int cellY,
            double z,
            @NotNull BlockShapeProbe probe
    ) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        double localX = x - blockX;
        double localZ = z - blockZ;

        double top = Double.NEGATIVE_INFINITY;
        for (BoundingBox box : probe.collisionBoxesAt(blockX, cellY, blockZ)) {
            if (containsPoint(box, localX, localZ)) {
                top = Math.max(top, cellY + box.getMaxY());
            }
        }
        return top == Double.NEGATIVE_INFINITY ? OptionalDouble.empty() : OptionalDouble.of(top);
    }

    /**
     * Whether the vertical span a standing body needs over {@code surface} is free of collision
     * at the sample point. Boxes are tested for genuine intrusion into the span, so a top-slab
     * ceiling whose underside clears the body's head is room, while a full block in the same cell
     * is not - the whole reason this is shape arithmetic and not a per-cell flag. The check starts
     * one cell below the surface because a tall block - a fence - rises through the cell boundary
     * from underneath.
     */
    private static boolean hasStandingRoomAbove(
            double x,
            double surface,
            double z,
            double standingRoomBlocks,
            int maxCellY,
            @NotNull BlockShapeProbe probe
    ) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        double localX = x - blockX;
        double localZ = z - blockZ;
        double roomTopY = surface + standingRoomBlocks;

        int firstCellY = (int) Math.floor(surface + EPSILON_BLOCKS) - 1;
        int lastCellY = Math.min((int) Math.floor(roomTopY - EPSILON_BLOCKS), maxCellY);
        for (int cellY = firstCellY; cellY <= lastCellY; cellY++) {
            if (cellIntrudesIntoRoom(probe, blockX, cellY, blockZ, localX, localZ, surface, roomTopY)) {
                return false;
            }
        }
        return true;
    }

    private static boolean cellIntrudesIntoRoom(
            @NotNull BlockShapeProbe probe,
            int blockX,
            int cellY,
            int blockZ,
            double localX,
            double localZ,
            double surface,
            double roomTopY
    ) {
        for (BoundingBox box : probe.collisionBoxesAt(blockX, cellY, blockZ)) {
            if (!containsPoint(box, localX, localZ)) {
                continue;
            }
            boolean risesAboveSurface = cellY + box.getMaxY() > surface + EPSILON_BLOCKS;
            boolean startsBelowRoomTop = cellY + box.getMinY() < roomTopY - EPSILON_BLOCKS;
            if (risesAboveSurface && startsBelowRoomTop) {
                return true;
            }
        }
        return false;
    }

    /**
     * Horizontal membership with the float-noise margin on every edge: a point exactly on the
     * seam between a stair's two halves belongs to both, and the higher one wins in the caller's
     * max.
     */
    private static boolean containsPoint(@NotNull BoundingBox box, double localX, double localZ) {
        return localX >= box.getMinX() - EPSILON_BLOCKS && localX <= box.getMaxX() + EPSILON_BLOCKS
                && localZ >= box.getMinZ() - EPSILON_BLOCKS && localZ <= box.getMaxZ() + EPSILON_BLOCKS;
    }
}
