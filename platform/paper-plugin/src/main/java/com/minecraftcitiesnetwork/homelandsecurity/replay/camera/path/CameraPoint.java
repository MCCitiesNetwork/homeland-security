package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * A point in the world as the planner does its geometry: immutable, world-free, registry-free.
 * <p>
 * Deliberately not {@link Vector}, which is mutable and would let one phase of the
 * plan quietly edit a point another phase already holds, and not {@link org.bukkit.Location}, which
 * drags a world reference through arithmetic that has no use for one. A point only becomes a
 * {@code Location} at the very edge, when a {@link CameraFrameImp} is built.
 */
record CameraPoint(double x, double y, double z) {

    @NotNull CameraPoint withY(double newY) {
        return new CameraPoint(x, newY, z);
    }

    double horizontalDistanceTo(@NotNull CameraPoint other) {
        double dx = other.x - x;
        double dz = other.z - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    double distanceTo(@NotNull CameraPoint other) {
        double dx = other.x - x;
        double dy = other.y - y;
        double dz = other.z - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static @NotNull CameraPoint lerp(@NotNull CameraPoint from, @NotNull CameraPoint to, double fraction) {
        return new CameraPoint(
                from.x + (to.x - from.x) * fraction,
                from.y + (to.y - from.y) * fraction,
                from.z + (to.z - from.z) * fraction);
    }

    int blockX() {
        return (int) Math.floor(x);
    }

    int blockY() {
        return (int) Math.floor(y);
    }

    int blockZ() {
        return (int) Math.floor(z);
    }
}
