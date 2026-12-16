package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The rectangle of chunks a search - or a whole batch of them - is allowed to read.
 * <p>
 * Separated from the searches themselves because the capture is the only part that must happen on
 * the main thread, and because the region is what makes a batch cheap: eight clues checked from one
 * scene share almost every chunk, so the honest unit of capture is the box around all of them at
 * once rather than one box per pair of endpoints. Copying the same chunk eight times costs eight
 * times the tick time and eight times the memory for one identical answer.
 *
 * @param minChunkX the westmost chunk, inclusive
 * @param maxChunkX the eastmost chunk, inclusive
 * @param minChunkZ the northmost chunk, inclusive
 * @param maxChunkZ the southmost chunk, inclusive
 */
record ChunkRegion(int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ) {

    /**
     * The chunk rectangle covering every one of these points plus the padding around them.
     *
     * @param points        at least one point; they must already be known to share a world
     * @param paddingBlocks blocks of world to keep around the points, so a route may leave the box
     *                      the points themselves span and come back
     */
    static @NotNull ChunkRegion around(@NotNull Collection<Location> points, int paddingBlocks) {
        if (points.isEmpty()) {
            throw new IllegalArgumentException("a chunk region needs at least one point to be built around");
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Location point : points) {
            minX = Math.min(minX, point.getBlockX());
            maxX = Math.max(maxX, point.getBlockX());
            minZ = Math.min(minZ, point.getBlockZ());
            maxZ = Math.max(maxZ, point.getBlockZ());
        }
        return new ChunkRegion(
                (minX - paddingBlocks) >> 4,
                (maxX + paddingBlocks) >> 4,
                (minZ - paddingBlocks) >> 4,
                (maxZ + paddingBlocks) >> 4);
    }

    /**
     * How many chunks this region covers, which is how many snapshots capturing it would copy.
     * <p>
     * long arithmetic: the points are caller input, and a pair from opposite ends of the world would
     * overflow an int multiplication before any budget check could refuse it.
     */
    long chunkCount() {
        return (long) (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
    }

    /**
     * Copies this region out of the live world. <strong>Main thread only</strong> - that is the whole
     * reason this method exists separately from the searches that read the result.
     *
     * @return a provider over the copies, thread-safe and safe to hand to any number of searches
     */
    @NotNull SnapshotNavigationPointProvider capture(@NotNull World world) {
        Map<Long, ChunkSnapshot> snapshots = new HashMap<>();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            captureColumn(world, chunkX, snapshots);
        }
        return new SnapshotNavigationPointProvider(snapshots, world.getMinHeight(), world.getMaxHeight());
    }

    private void captureColumn(@NotNull World world, int chunkX, @NotNull Map<Long, ChunkSnapshot> snapshots) {
        for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
            // Never force terrain generation for a route search: getChunkAt would generate a
            // missing chunk, so it is guarded. An ungenerated chunk is simply absent from the
            // map, and the provider fences the search at its edge.
            if (!world.isChunkGenerated(chunkX, chunkZ)) {
                continue;
            }
            snapshots.put(
                    SnapshotNavigationPointProvider.chunkKey(chunkX, chunkZ),
                    world.getChunkAt(chunkX, chunkZ).getChunkSnapshot());
        }
    }
}
