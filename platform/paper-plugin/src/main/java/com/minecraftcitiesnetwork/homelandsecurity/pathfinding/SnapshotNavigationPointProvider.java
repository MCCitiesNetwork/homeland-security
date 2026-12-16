package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import de.bsommerfeld.pathetic.api.pathing.context.EnvironmentContext;
import de.bsommerfeld.pathetic.api.provider.NavigationPoint;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Answers the pathfinding engine's traversability questions from {@link ChunkSnapshot}s captured
 * on the main thread, so the search itself can run anywhere.
 * <p>
 * The engine runs its A* loop on its own executor, and Bukkit's live world may only be read on the
 * main thread. Snapshots square that circle: each one is an immutable copy of a chunk's blocks, and
 * this provider holds an immutable map of them, so it is thread-safe by construction - no locks,
 * because nothing here can change after the constructor returns.
 * <p>
 * A position counts as walkable when a player-sized actor could stand in it: the block at the feet
 * and the block at the head impose no collision box, and the block underfoot is solid enough to
 * stand on. Anything outside the captured chunks or the world's build range is simply not
 * traversable, which fences the search inside the region that was captured for it - the engine
 * needs no separate bounds check.
 */
public final class SnapshotNavigationPointProvider implements NavigationPointProvider {

    /*
     * NavigationPoint carries one boolean and the engine asks for one per neighbor per iteration,
     * so the two possible answers are shared constants rather than a fresh allocation each time.
     */
    private static final @NotNull NavigationPoint WALKABLE = () -> true;
    private static final @NotNull NavigationPoint BLOCKED = () -> false;

    private final @NotNull Map<Long, ChunkSnapshot> snapshotsByChunkKey;
    private final int minHeightInclusive;
    private final int maxHeightExclusive;

    /**
     * @param snapshotsByChunkKey the captured chunks, keyed by {@link #chunkKey(int, int)}; copied
     *                            defensively so the provider stays immutable whatever the caller
     *                            does with its map afterwards
     * @param minHeightInclusive  the world's minimum build height, as {@code World.getMinHeight()}
     * @param maxHeightExclusive  the world's maximum build height, as {@code World.getMaxHeight()}
     */
    public SnapshotNavigationPointProvider(
            @NotNull Map<Long, ChunkSnapshot> snapshotsByChunkKey,
            int minHeightInclusive,
            int maxHeightExclusive
    ) {
        this.snapshotsByChunkKey = Map.copyOf(snapshotsByChunkKey);
        this.minHeightInclusive = minHeightInclusive;
        this.maxHeightExclusive = maxHeightExclusive;
    }

    /**
     * Packs chunk coordinates into one map key. Defined here so the code capturing snapshots and
     * the code reading them agree on the packing by construction rather than by convention.
     */
    public static long chunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFF_FFFFL);
    }

    @Override
    public @NotNull NavigationPoint getNavigationPoint(@NotNull PathPosition position, @Nullable EnvironmentContext environmentContext) {
        boolean walkable = isWalkable(position.getFlooredX(), position.getFlooredY(), position.getFlooredZ());
        return walkable ? WALKABLE : BLOCKED;
    }

    private boolean isWalkable(int x, int y, int z) {
        // The check reads y-1 through y+1, so all three must be inside the world's build range.
        // Rejecting the edge rows also means the search can never walk off the top or bottom.
        if (y - 1 < minHeightInclusive || y + 1 >= maxHeightExclusive) {
            return false;
        }
        ChunkSnapshot chunk = snapshotsByChunkKey.get(chunkKey(x >> 4, z >> 4));
        if (chunk == null) {
            // Not captured: outside the padded region, or the chunk was never generated. Either
            // way the honest answer is "cannot walk here", which keeps the search in bounds.
            return false;
        }
        int localX = x & 0xF;
        int localZ = z & 0xF;
        return isPassable(chunk.getBlockType(localX, y, localZ))
                && isPassable(chunk.getBlockType(localX, y + 1, localZ))
                && chunk.getBlockType(localX, y - 1, localZ).isSolid();
    }

    /**
     * Whether an actor can occupy the space a block of this material fills.
     * <p>
     * {@code !isCollidable()} rather than {@code isAir()}: air is passable but so are grass,
     * flowers, water and every other block without a collision box, and treating those as walls
     * would fail paths across any decorated ground. {@code isCollidable()} is safe to call here
     * because a snapshot only ever holds block materials, and it throws only for non-blocks.
     * The ground check above deliberately uses {@link Material#isSolid()} instead - "can be stood
     * upon" - because collidable-but-not-solid oddities like carpet are not honest footing at
     * whole-block resolution.
     */
    private static boolean isPassable(@NotNull Material material) {
        return !material.isCollidable() || isOpenableByHand(material);
    }

    /**
     * Whether a player would simply open this and walk through.
     * <p>
     * A snapshot carries materials, not block data, so a door here has no open-or-shut state to read
     * - and it does not need one, because a detective walking a crime scene opens whatever is shut.
     * Treating a doorway as a wall walls the search into whichever room it started in: a death
     * indoors then has its whole scene confined to one room, and every clue past the door reads as
     * unreachable and is handed over instead of searched for.
     * <p>
     * Iron is excluded because it genuinely is a wall without a redstone signal, which a detective
     * has no way to provide. Trapdoors are excluded too, for the opposite reason: a shut one is
     * usually the floor over a shaft, and calling it passable would let a route step into the hole.
     * <p>
     * Only about walking <em>through</em>. Burying a clue in an openable is refused separately, and
     * stays refused - the brushable overwrite would corrupt it.
     */
    private static boolean isOpenableByHand(@NotNull Material material) {
        return material != Material.IRON_DOOR
                && (Tag.DOORS.isTagged(material) || Tag.FENCE_GATES.isTagged(material));
    }
}
