package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import org.jetbrains.annotations.NotNull;

/**
 * A scripted world for the camera tests: a scene drawn as text, one row per Z, one character per X,
 * every column spanning the whole build height.
 * <p>
 * Stands in for the captured region rather than for a {@code ChunkSnapshot}, because
 * {@link CameraCells} is the seam every phase of the plan actually reads - the raytrace, the orbit
 * hunt and the detour engine all ask whether a cell is passable and nothing else. Drawing the
 * answer directly keeps a test about a blocked sight line about the sight line, and means these
 * tests need no server: the material rule's registry-backed branch never runs.
 * <p>
 * Full-height columns on purpose: the camera flies, so a waist-high wall would just be flown over
 * and the test would stop testing the detour. A drawn wall here is a wall however the camera comes
 * at it.
 * <p>
 * Characters: {@code .} an open column (air), {@code g} a glass column - passable exactly like air,
 * spelled differently so a test about the glass rule says so - and {@code #} a blocked column.
 * Anything outside the drawn rectangle or the build range is blocked, which fences every search
 * exactly the way an uncaptured chunk does in production.
 */
final class CameraCellGrid implements CameraCells {

    /** The build range the drawing exists in; production worlds answer theirs from the capture. */
    static final int MIN_Y = 0;
    static final int MAX_Y = 256;

    private final String[] rows;

    /**
     * @param rows one string per Z, north to south, each the same length; index 0 is z = 0 and
     *             character 0 is x = 0
     */
    CameraCellGrid(@NotNull String... rows) {
        this.rows = rows.clone();
    }

    @Override
    public boolean isPassable(int blockX, int blockY, int blockZ) {
        if (blockY < MIN_Y || blockY >= MAX_Y) {
            return false;
        }
        if (blockZ < 0 || blockZ >= rows.length) {
            return false;
        }
        String row = rows[blockZ];
        if (blockX < 0 || blockX >= row.length()) {
            return false;
        }
        return row.charAt(blockX) != '#';
    }
}
