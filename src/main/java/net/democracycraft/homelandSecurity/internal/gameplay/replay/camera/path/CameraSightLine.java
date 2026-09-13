package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import org.jetbrains.annotations.NotNull;

/**
 * Whether a straight segment stays inside passable cells the whole way - the one geometric
 * question behind both of the planner's world rules.
 * <p>
 * Asked twice per plan, with the same answer meaning two different things:
 * <ul>
 *     <li><b>Sight:</b> a frame is only authored where its focus is visible from its camera spot,
 *     and visible means the segment between them crosses nothing a sight line stops at.</li>
 *     <li><b>Flight:</b> the straight ride between two consecutive frames is only ridden as
 *     authored when it crosses nothing a camera may not pass through; otherwise it is rerouted.</li>
 * </ul>
 * The two share one implementation because {@link CameraCells} deliberately gives one answer for
 * both - see-through and fly-through are the same set for a bodyless camera.
 * <p>
 * The walk is exact voxel traversal (Amanatides-Woo), not sampling: every cell the segment passes
 * through is visited exactly once, so a wall one block thick cannot slip between two sample points.
 */
final class CameraSightLine {

    private CameraSightLine() {
    }

    /** Whether every cell the segment from {@code from} to {@code to} passes through is passable. */
    static boolean clear(@NotNull CameraCells cells, @NotNull CameraPoint from, @NotNull CameraPoint to) {
        int x = from.blockX();
        int y = from.blockY();
        int z = from.blockZ();
        int endX = to.blockX();
        int endY = to.blockY();
        int endZ = to.blockZ();

        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double dz = to.z() - from.z();

        int stepX = (int) Math.signum(dx);
        int stepY = (int) Math.signum(dy);
        int stepZ = (int) Math.signum(dz);

        double tMaxX = boundaryDistance(from.x(), dx);
        double tMaxY = boundaryDistance(from.y(), dy);
        double tMaxZ = boundaryDistance(from.z(), dz);
        double tDeltaX = dx == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tDeltaY = dy == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tDeltaZ = dz == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dz);

        // The walk crosses exactly one cell boundary per iteration, so the cell count bounds it.
        // The guard exists anyway: floating point at a corner could otherwise loop forever.
        int guard = Math.abs(endX - x) + Math.abs(endY - y) + Math.abs(endZ - z) + 1;
        for (int i = 0; i < guard; i++) {
            if (!cells.isPassable(x, y, z)) {
                return false;
            }
            if (x == endX && y == endY && z == endZ) {
                return true;
            }
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                x += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
        return cells.isPassable(endX, endY, endZ);
    }

    /**
     * The segment parameter at which the walk first leaves the starting cell along one axis:
     * distance to the next cell boundary in the direction of travel, divided by the speed along
     * that axis. Infinite for an axis the segment does not move along.
     */
    private static double boundaryDistance(double origin, double delta) {
        if (delta == 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        double cellFraction = origin - Math.floor(origin);
        double toBoundary = delta > 0.0 ? 1.0 - cellFraction : cellFraction;
        return toBoundary / Math.abs(delta);
    }
}
