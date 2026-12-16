package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.processing.ValidationProcessor;
import de.bsommerfeld.pathetic.api.pathing.processing.context.EvaluationContext;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.jetbrains.annotations.NotNull;

/**
 * Judges a single flight step of a detouring camera: free movement in all three dimensions, but
 * never through anything a camera may not pass.
 * <p>
 * The camera flies, so there is no ground requirement - that is the whole difference from the
 * walkers' step rule. What it keeps from that rule is the refusal to cut corners:
 * {@link NeighborStrategies#DIAGONAL_3D} offers all 26 cells of the surrounding cube, and a
 * diagonal move between two open cells still sweeps past the cells it does not land in. A camera
 * taking that shortcut between two stone corners visibly clips both, so a step that moves on more
 * than one axis requires every single-axis neighbour it slides past to be passable too.
 */
final class CameraFlightRule implements ValidationProcessor {

    /** Stateless, so one instance serves every search rather than one per configuration. */
    static final @NotNull CameraFlightRule INSTANCE = new CameraFlightRule();

    private CameraFlightRule() {
    }

    @Override
    public boolean isValid(@NotNull EvaluationContext context) {
        PathPosition previous = context.getPreviousPathPosition();
        if (previous == null) {
            return permitsStart(context.getCurrentPathPosition(), context.getNavigationPointProvider());
        }
        return permits(previous, context.getCurrentPathPosition(), context.getNavigationPointProvider());
    }

    /**
     * Whether a camera could start here. The start node is not a step at all, so only the cell itself is
     * judged.
     */
    static boolean permitsStart(@NotNull PathPosition current, @NotNull NavigationPointProvider cells) {
        return passable(cells, current.getFlooredX(), current.getFlooredY(), current.getFlooredZ());
    }

    /**
     * Whether a camera could make this step.
     *
     * @param previous where the step comes from
     * @param current  where the step lands
     * @param cells    which cells a camera may pass through
     */
    static boolean permits(
            @NotNull PathPosition previous,
            @NotNull PathPosition current,
            @NotNull NavigationPointProvider cells
    ) {
        if (!passable(cells, current.getFlooredX(), current.getFlooredY(), current.getFlooredZ())) {
            return false;
        }

        int dx = current.getFlooredX() - previous.getFlooredX();
        int dy = current.getFlooredY() - previous.getFlooredY();
        int dz = current.getFlooredZ() - previous.getFlooredZ();

        if (Math.abs(dx) > 1 || Math.abs(dy) > 1 || Math.abs(dz) > 1) {
            // True of every offset the 26-cell strategy produces, and stated anyway so the rule
            // stays honest if the strategy is ever widened.
            return false;
        }

        int axesMoved = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
        if (axesMoved <= 1) {
            return true;
        }
        // A diagonal slides past the single-axis neighbours it does not land in; each one must be
        // open or the camera visibly grazes it on the way through.
        if (dx != 0 && !passable(cells, previous.getFlooredX() + dx, previous.getFlooredY(), previous.getFlooredZ())) {
            return false;
        }
        if (dy != 0 && !passable(cells, previous.getFlooredX(), previous.getFlooredY() + dy, previous.getFlooredZ())) {
            return false;
        }
        return dz == 0 || passable(cells, previous.getFlooredX(), previous.getFlooredY(), previous.getFlooredZ() + dz);
    }

    private static boolean passable(@NotNull NavigationPointProvider cells, int x, int y, int z) {
        return cells.getNavigationPoint(PathPosition.of(x, y, z)).isTraversable();
    }
}
