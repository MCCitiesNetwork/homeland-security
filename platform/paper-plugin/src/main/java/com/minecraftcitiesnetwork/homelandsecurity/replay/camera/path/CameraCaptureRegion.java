package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rectangle of chunks one camera plan is allowed to read: the box around every keyframe of
 * every track, padded by how far the camera can stray from the actors.
 * <p>
 * The same shape as the walkable searches' region and deliberately not that class - it is
 * package-private to the pathfinding utilities and shared by the clue and actor searches, and its
 * capture hands back their standability provider. This one is the camera's: it feeds
 * {@link SnapshotCameraCells}, whose rule is flight, not footing.
 * <p>
 * Separated from the planning itself because the capture is the only part that must happen on the
 * main thread, and because the box is what the budget check is made against before any chunk is
 * copied.
 *
 * @param minChunkX the westmost chunk, inclusive
 * @param maxChunkX the eastmost chunk, inclusive
 * @param minChunkZ the northmost chunk, inclusive
 * @param maxChunkZ the southmost chunk, inclusive
 */
record CameraCaptureRegion(int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ) {

    /**
     * The chunk rectangle covering every keyframe of every track plus the padding around them.
     *
     * @param timeline      the script being filmed; must have at least one track
     * @param paddingBlocks blocks of world kept around the outermost keyframes, so the follow
     *                      distance, the orbit hunt and a detour may all leave the box the actors
     *                      themselves span
     */
    static @NotNull CameraCaptureRegion around(@NotNull ReplayTimeline timeline, int paddingBlocks) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        List<ReplayKeyframe> keyframes = timeline.tracks().stream().flatMap(track -> track.keyframes().stream()).toList();
        if (keyframes.isEmpty()) {
            throw new IllegalArgumentException("a capture region needs at least one keyframe to be built around");
        }
        for (ReplayKeyframe keyframe : keyframes) {
            minX = Math.min(minX, (int) Math.floor(keyframe.x()));
            maxX = Math.max(maxX, (int) Math.floor(keyframe.x()));
            minZ = Math.min(minZ, (int) Math.floor(keyframe.z()));
            maxZ = Math.max(maxZ, (int) Math.floor(keyframe.z()));
        }
        return new CameraCaptureRegion(
                (minX - paddingBlocks) >> 4,
                (maxX + paddingBlocks) >> 4,
                (minZ - paddingBlocks) >> 4,
                (maxZ + paddingBlocks) >> 4);
    }

    /**
     * How many chunks this region covers, which is how many snapshots capturing it would copy.
     * long arithmetic so keyframes from opposite ends of the world cannot overflow the budget
     * check that reads this.
     */
    long chunkCount() {
        return (long) (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
    }

    /**
     * Copies this region out of the live world. <strong>Main thread only</strong> - that is the
     * whole reason this method exists separately from the searches that read the result.
     *
     * @param seeThroughLeaves whether the cell rule treats leaves as open, from the config
     * @return the camera's cells over the copies, thread-safe and safe to hand to any search
     */
    @NotNull SnapshotCameraCells capture(@NotNull World world, boolean seeThroughLeaves) {
        Map<Long, ChunkSnapshot> snapshots = new HashMap<>();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            captureColumn(world, chunkX, snapshots);
        }
        return new SnapshotCameraCells(snapshots, world.getMinHeight(), world.getMaxHeight(), seeThroughLeaves);
    }

    private void captureColumn(@NotNull World world, int chunkX, @NotNull Map<Long, ChunkSnapshot> snapshots) {
        for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
            // Never force terrain generation for a camera ride: getChunkAt would generate a
            // missing chunk, so it is guarded. An ungenerated chunk is simply absent from the
            // map, and the cells fence every search at its edge.
            if (!world.isChunkGenerated(chunkX, chunkZ)) {
                continue;
            }
            snapshots.put(
                    SnapshotCameraCells.chunkKey(chunkX, chunkZ),
                    world.getChunkAt(chunkX, chunkZ).getChunkSnapshot());
        }
    }
}
