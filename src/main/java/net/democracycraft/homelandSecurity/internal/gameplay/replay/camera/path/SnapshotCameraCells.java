package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * {@link CameraCells} over {@link ChunkSnapshot}s captured on the main thread, so the plan's
 * searches can run anywhere. Immutable by construction - the map is copied, the snapshots are
 * copies themselves - which is what makes it safe to hand to the detour engine's executor.
 * <p>
 * The material rule, per family, most specific first:
 * <ul>
 *     <li><b>Glass and glass panes</b> (plain, tinted, every stained colour) - passable. The user
 *     rule verbatim: the camera may sit in the middle of glass, look through it and fly through it.</li>
 *     <li><b>Leaves</b> - passable when the config says foliage is see-through, walls when it does
 *     not. One toggle for sight and flight both, because a camera parked where it cannot see is the
 *     same broken picture as one clipping through a canopy.</li>
 *     <li><b>Slabs, stairs and trapdoors</b> - never passable, named explicitly because they are the
 *     trap: they render mostly open, {@code isCollidable()}-style checks are tempted to argue about
 *     them, and a camera cutting through the solid half reads as broken every time.</li>
 *     <li><b>Everything else</b> - passable exactly when it has no collision box: air, water, tall
 *     grass, torches, banners. Anything a body collides with, a sight line and a camera ride stop
 *     at.</li>
 * </ul>
 * A cell outside the captured chunks or the world's build range answers not passable, which fences
 * every search inside the region that was captured for it.
 */
final class SnapshotCameraCells implements CameraCells {

    private final @NotNull Map<Long, ChunkSnapshot> snapshotsByChunkKey;
    private final int minHeightInclusive;
    private final int maxHeightExclusive;
    private final boolean seeThroughLeaves;

    SnapshotCameraCells(
            @NotNull Map<Long, ChunkSnapshot> snapshotsByChunkKey,
            int minHeightInclusive,
            int maxHeightExclusive,
            boolean seeThroughLeaves
    ) {
        this.snapshotsByChunkKey = Map.copyOf(snapshotsByChunkKey);
        this.minHeightInclusive = minHeightInclusive;
        this.maxHeightExclusive = maxHeightExclusive;
        this.seeThroughLeaves = seeThroughLeaves;
    }

    /**
     * Packs chunk coordinates into one map key. Defined here so the code capturing snapshots and
     * the code reading them agree on the packing by construction rather than by convention.
     */
    static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFF_FFFFL);
    }

    @Override
    public boolean isPassable(int blockX, int blockY, int blockZ) {
        if (blockY < minHeightInclusive || blockY >= maxHeightExclusive) {
            return false;
        }
        ChunkSnapshot chunk = snapshotsByChunkKey.get(chunkKey(blockX >> 4, blockZ >> 4));
        if (chunk == null) {
            // Not captured: outside the padded region, or the chunk was never generated. Either
            // way the honest answer is that the camera does not go there.
            return false;
        }
        return isPassableMaterial(chunk.getBlockType(blockX & 0xF, blockY, blockZ & 0xF), seeThroughLeaves);
    }

    /**
     * The material rule the class javadoc documents. The named families are decided by name, before
     * any registry-backed call: partly because a name cannot change its mind per block state, and
     * partly so the families the user named explicitly - glass allowed, slabs, stairs and trapdoors
     * forbidden - are testable without a running server, which {@link Material#isCollidable()} is
     * not.
     */
    static boolean isPassableMaterial(@NotNull Material material, boolean seeThroughLeaves) {
        if (isGlass(material)) {
            return true;
        }
        if (isLeaves(material)) {
            return seeThroughLeaves;
        }
        if (isForbiddenPartialBlock(material)) {
            return false;
        }
        return !material.isCollidable();
    }

    /** Glass blocks and panes, plain, tinted and all sixteen stained colours of each. */
    private static boolean isGlass(@NotNull Material material) {
        String name = material.name();
        return name.equals("GLASS")
                || name.equals("TINTED_GLASS")
                || name.equals("GLASS_PANE")
                || name.endsWith("_STAINED_GLASS")
                || name.endsWith("_STAINED_GLASS_PANE");
    }

    private static boolean isLeaves(@NotNull Material material) {
        return material.name().endsWith("_LEAVES");
    }

    /**
     * The three families that are partially open to the eye and still forbidden to the camera:
     * every slab, every staircase, every trapdoor, whatever they are made of.
     */
    private static boolean isForbiddenPartialBlock(@NotNull Material material) {
        String name = material.name();
        return name.endsWith("_SLAB") || name.endsWith("_STAIRS") || name.endsWith("_TRAPDOOR");
    }
}
