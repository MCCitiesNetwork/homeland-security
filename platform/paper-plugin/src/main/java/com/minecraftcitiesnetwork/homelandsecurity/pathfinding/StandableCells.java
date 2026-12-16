package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Puts a search endpoint on ground somebody could stand on.
 * <p>
 * Every endpoint a search is handed is a reconstructed position rather than a recorded one: a melee
 * offset lands half a block inside a wall, a shot origin hangs in the air, a clue is buried
 * <em>inside</em> the block it was hidden in. A search whose start or target cell is untraversable
 * fails instantly - which for the replay actors means the caller's silent straight-line fallback,
 * the through-the-wall walk the pathfinder exists to prevent, and for the clue check means a
 * perfectly reachable clue reported as unreachable.
 */
final class StandableCells {

    /**
     * Which columns to try, in order. The endpoint's own column first: a sideways shift is a last
     * resort for an endpoint inside a wall, not a routine nudge, and preferring the own column keeps
     * the snap honest. The one block sideways is deliberately not configurable, because a wider
     * sideways sweep stops being a nudge and starts moving the endpoint somewhere else entirely.
     */
    private static final int @NotNull [][] COLUMN_OFFSETS = {
            {0, 0},
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private StandableCells() {
    }

    /**
     * The nearest cell to an endpoint a player could stand in, or empty when nothing within the scan
     * window stands.
     * <p>
     * Searched top down within each column so a clue buried in the floor snaps to the cell above it -
     * where the detective's feet would be - rather than to whatever hollow lies underneath.
     *
     * @param cells         what the search will read; anything outside its captured region or the
     *                      world's build range answers untraversable, which is what bounds this scan
     * @param scanUpBlocks  how far above the endpoint to look
     * @param scanDownBlocks how far below the endpoint to look
     */
    static @NotNull Optional<PathPosition> nearest(
            @NotNull NavigationPointProvider cells,
            int blockX,
            int blockY,
            int blockZ,
            int scanUpBlocks,
            int scanDownBlocks
    ) {
        for (int[] columnOffset : COLUMN_OFFSETS) {
            Optional<PathPosition> found = topmostStandableInColumn(
                    cells, blockX + columnOffset[0], blockZ + columnOffset[1], blockY + scanUpBlocks, blockY - scanDownBlocks);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static @NotNull Optional<PathPosition> topmostStandableInColumn(
            @NotNull NavigationPointProvider cells,
            int columnX,
            int columnZ,
            int topY,
            int bottomY
    ) {
        for (int feetY = topY; feetY >= bottomY; feetY--) {
            PathPosition candidate = PathPosition.of(columnX, feetY, columnZ);
            if (cells.getNavigationPoint(candidate).isTraversable()) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
}
