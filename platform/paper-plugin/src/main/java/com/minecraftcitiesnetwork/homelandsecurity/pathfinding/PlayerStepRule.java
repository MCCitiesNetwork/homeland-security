package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.processing.ValidationProcessor;
import de.bsommerfeld.pathetic.api.pathing.processing.context.EvaluationContext;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.jetbrains.annotations.NotNull;

/**
 * Judges a single step the way a player's body would, not the way a point moving through a grid can.
 * <p>
 * {@link NeighborStrategies#DIAGONAL_3D} offers all 26 cells of the surrounding cube, and the only
 * check the replay pathfinder makes is that the destination is somewhere a player could stand. That
 * is right for walking an actor roughly along a route somebody really walked, and wrong for deciding
 * whether a detective can reach a clue: a point squeezes diagonally between two blocks that touch at
 * a corner, and a player - who is wider than a point - simply cannot. A clue behind such a pinch
 * would be judged reachable and left buried where nobody can get to it.
 * <p>
 * So this rule reads the <em>step</em>, which is what {@link EvaluationContext#getPreviousPathPosition()}
 * makes possible, rather than only the cell the step lands in:
 * <ol>
 *     <li><b>The destination is standable.</b> The same check the replay search makes, kept here so
 *     this rule stands alone rather than depending on being listed beside another one.</li>
 *     <li><b>No step moves more than one block on any axis.</b> True of every offset the 26-cell
 *     strategy produces, and stated anyway so the rule stays honest if the strategy is ever
 *     widened - a two-block hop is not a step a walking player has.</li>
 *     <li><b>A step that changes height moves along exactly one horizontal axis.</b> A player climbs
 *     one axis at a time; a corner that rises at the same time is the engine collapsing two moves
 *     into one, and if either of those two moves is not itself standable the player cannot make the
 *     pair. Elevation change is still allowed, so stairs and hills stay walkable - it is only the
 *     rising <em>corner</em> that has to be spelt out as two steps.</li>
 *     <li><b>A flat diagonal needs both cells beside it.</b> The two cells the corner is cut across -
 *     the one straight ahead on X and the one straight ahead on Z - must both be standable, because
 *     the player's width passes through both of them. Clause 3 has already forced the step flat, so
 *     there is exactly one height at which to ask.</li>
 * </ol>
 * Deliberately strict in one direction only. Refusing a step a player could actually make costs a
 * clue its burial spot and nothing more; accepting one they cannot is the bug this exists to stop.
 */
final class PlayerStepRule implements ValidationProcessor {

    /** Stateless, so one instance serves every search rather than one per configuration. */
    static final @NotNull PlayerStepRule INSTANCE = new PlayerStepRule();

    private PlayerStepRule() {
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
     * Whether a player could start here. The start node is not a step at all, so only the cell itself is
     * judged.
     */
    static boolean permitsStart(@NotNull PathPosition current, @NotNull NavigationPointProvider cells) {
        return standable(cells, current.getFlooredX(), current.getFlooredY(), current.getFlooredZ());
    }

    /**
     * Whether a player could make this step.
     *
     * @param previous where the step comes from
     * @param current  where the step lands
     * @param cells    which cells a player can stand in
     */
    static boolean permits(
            @NotNull PathPosition previous,
            @NotNull PathPosition current,
            @NotNull NavigationPointProvider cells
    ) {
        if (!standable(cells, current.getFlooredX(), current.getFlooredY(), current.getFlooredZ())) {
            return false;
        }

        int dx = current.getFlooredX() - previous.getFlooredX();
        int dy = current.getFlooredY() - previous.getFlooredY();
        int dz = current.getFlooredZ() - previous.getFlooredZ();

        if (Math.abs(dx) > 1 || Math.abs(dy) > 1 || Math.abs(dz) > 1) {
            return false;
        }
        if (dy != 0 && Math.abs(dx) + Math.abs(dz) != 1) {
            return false;
        }
        if (dx != 0 && dz != 0) {
            // dy is 0 here by the clause above, so both flanking cells sit at the step's own height.
            int y = current.getFlooredY();
            return standable(cells, previous.getFlooredX() + dx, y, previous.getFlooredZ())
                    && standable(cells, previous.getFlooredX(), y, previous.getFlooredZ() + dz);
        }
        return true;
    }

    private static boolean standable(@NotNull NavigationPointProvider cells, int x, int y, int z) {
        return cells.getNavigationPoint(PathPosition.of(x, y, z)).isTraversable();
    }
}
