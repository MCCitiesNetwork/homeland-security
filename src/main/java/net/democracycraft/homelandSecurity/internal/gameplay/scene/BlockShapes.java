package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * What a block's collision shape says about burying a clue in it and walking over it.
 * <p>
 * Read off the boxes {@code Block.getCollisionShape()} returns, which are local to the block: a
 * full cube is one box from 0 to 1 on every axis. Kept apart from the world so the rules are
 * tested without a server.
 */
public final class BlockShapes {

    /**
     * How far above the block a player stands on they can reach by jumping. A jump lifts a player
     * about 1.25 blocks: a full block from the ground, but not a fence or wall (1.5), and not a
     * full block from a bottom slab.
     */
    public static final double MAX_STEP_UP = 1.25;

    private static final double EPSILON = 1.0E-6;

    private BlockShapes() {
    }

    /**
     * Whether the block is exactly one full cube.
     * <p>
     * Only such a block can hold a clue. On the server the clue is a full cube of suspicious sand,
     * while players are shown the block it replaced. Where that block is anything less - a fence,
     * a wall, a pane, even a dirt path a sixteenth short - players walk into a cube they cannot see
     * and are pulled back, and the moment the disguise slips they see a cube of sand in a fence line.
     */
    public static boolean fillsBlock(@NotNull Collection<BoundingBox> boxes) {
        if (boxes.size() != 1) {
            return false;
        }
        BoundingBox box = boxes.iterator().next();
        return near(box.getMinX(), 0) && near(box.getMinY(), 0) && near(box.getMinZ(), 0)
                && near(box.getMaxX(), 1) && near(box.getMaxY(), 1) && near(box.getMaxZ(), 1);
    }

    /**
     * How high above its own base a player standing on this block stands: 1 for a full block, 0.5
     * for a bottom slab, 1.5 for a fence or wall. A block with no collision counts as full.
     */
    public static double topHeight(@NotNull Collection<BoundingBox> boxes) {
        if (boxes.isEmpty()) {
            return 1;
        }
        double top = 0;
        for (BoundingBox box : boxes) {
            top = Math.max(top, box.getMaxY());
        }
        return top;
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value - expected) < EPSILON;
    }
}
