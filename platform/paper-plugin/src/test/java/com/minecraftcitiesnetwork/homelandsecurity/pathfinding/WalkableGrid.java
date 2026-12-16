package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import de.bsommerfeld.pathetic.api.pathing.context.EnvironmentContext;
import de.bsommerfeld.pathetic.api.provider.NavigationPoint;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A scripted world for the reachability tests: a scene drawn as text, one row per Z, one character
 * per X, at a single floor height.
 * <p>
 * Stands in for the captured region rather than for a {@code ChunkSnapshot}, because that is the
 * seam the search actually reads - the engine asks a {@link NavigationPointProvider} whether a cell
 * can be stood in and nothing else. Drawing the answer directly keeps a test about a diagonal pinch
 * about the diagonal pinch, rather than about which materials the snapshot happens to hold. It also
 * means these tests need no server: {@code Material.isSolid()} goes through the block registry, which
 * only a running one has.
 * <p>
 * Characters: {@code .} a cell a player can stand in, {@code #} anything they cannot - a wall, a
 * gap, the far side of a pane of bedrock. Nothing outside the drawn rectangle stands, which fences
 * every search exactly the way an uncaptured chunk does in production.
 */
final class WalkableGrid implements NavigationPointProvider {

    private static final NavigationPoint STANDABLE = () -> true;
    private static final NavigationPoint BLOCKED = () -> false;

    /** The one height the drawing describes; every other Y is solid rock as far as a search knows. */
    static final int FLOOR_Y = 64;

    /** A cell's identity. A record rather than packed bits, so a test can never fail on a collision. */
    private record Cell(int x, int y, int z) {
    }

    private final Set<Cell> standable = new LinkedHashSet<>();

    /**
     * @param rows one string per Z, north to south, each the same length; index 0 is z = 0 and
     *             character 0 is x = 0
     */
    WalkableGrid(String @NotNull ... rows) {
        for (int z = 0; z < rows.length; z++) {
            addRow(rows[z], z);
        }
    }

    private void addRow(String row, int z) {
        for (int x = 0; x < row.length(); x++) {
            if (row.charAt(x) == '.') {
                standable.add(new Cell(x, FLOOR_Y, z));
            }
        }
    }

    @Override
    public NavigationPoint getNavigationPoint(@NotNull PathPosition position, @Nullable EnvironmentContext environmentContext) {
        boolean walkable = standable.contains(
                new Cell(position.getFlooredX(), position.getFlooredY(), position.getFlooredZ()));
        return walkable ? STANDABLE : BLOCKED;
    }

    /** A location on this grid's floor, with no world - nothing under test reads one. */
    static @NotNull Location at(int x, int z) {
        return new Location(null, x, FLOOR_Y, z);
    }

    /**
     * A location a clue would be buried at: the solid block under the standable cell, which is what
     * the crime scene records and hands to the check.
     */
    static @NotNull Location buriedAt(int x, int z) {
        return new Location(null, x, FLOOR_Y - 1, z);
    }

    static @NotNull PathPosition position(int x, int z) {
        return PathPosition.of(x, FLOOR_Y, z);
    }
}
