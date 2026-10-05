package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable;

import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

/**
 * Where vanilla draws the item poking out of a suspicious block, so the clue's display can stand in
 * for it.
 * <p>
 * Players are shown the block a clue replaced, never the suspicious sand, so their game never draws
 * the item itself. The numbers are vanilla's own, read out of the 1.21.8 client's
 * {@code BrushableBlockRenderer}: the item sits a quarter block inside the brushed face and moves
 * out by 0.075 per stage, at half size, turned about the vertical axis.
 */
public final class BrushPose {

    /** Half size, as vanilla draws it. */
    public static final float SCALE = 0.5f;

    private static final double STAGE_STEP = 0.75 / 10;

    private BrushPose() {
    }

    /**
     * Where the item's centre sits, relative to the block's minimum corner.
     *
     * @param face  the face being brushed
     * @param stage the block's dusted stage, 0 before the first stroke
     */
    public static @NotNull Vector offset(@NotNull BlockFace face, int stage) {
        double out = stage * STAGE_STEP;
        double x = 0.5;
        double y = 0;
        double z = 0.5;
        switch (face) {
            case EAST -> x = 0.73 + out;
            case WEST -> x = 0.25 - out;
            case UP -> y = 0.25 + out;
            case DOWN -> y = -0.23 - out;
            case NORTH -> z = 0.25 - out;
            case SOUTH -> z = 0.73 + out;
            default -> {
                // Not a block face a brush can hit; vanilla leaves the item in the middle.
            }
        }
        // Vanilla lifts the whole pose half a block before placing it.
        return new Vector(x, y + 0.5, z);
    }

    /**
     * How far the item is turned about the vertical axis, in degrees, as vanilla turns it: 86, or
     * 176 when brushing an east or west face.
     */
    public static float yawDegrees(@NotNull BlockFace face) {
        boolean eastOrWest = face == BlockFace.EAST || face == BlockFace.WEST;
        return 75 + (eastOrWest ? 90 : 0) + 11;
    }
}
