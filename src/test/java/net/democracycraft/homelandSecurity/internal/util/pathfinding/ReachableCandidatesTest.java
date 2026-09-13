package net.democracycraft.homelandSecurity.internal.util.pathfinding;

import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.Pathfinder;
import de.bsommerfeld.pathetic.api.pathing.configuration.PathfinderConfiguration;
import de.bsommerfeld.pathetic.api.pathing.processing.ValidationProcessor;
import de.bsommerfeld.pathetic.api.pathing.result.PathState;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import de.bsommerfeld.pathetic.engine.factory.AStarPathfinderFactory;
import net.democracycraft.homelandSecurity.internal.data.config.game.pathfinding.PathfindingConfig;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static net.democracycraft.homelandSecurity.internal.util.pathfinding.WalkableGrid.at;
import static net.democracycraft.homelandSecurity.internal.util.pathfinding.WalkableGrid.buriedAt;
import static net.democracycraft.homelandSecurity.internal.util.pathfinding.WalkableGrid.position;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The whole check, engine and all, over a scripted scene. No server: the search reads cells through
 * the provider, so a drawn grid is the same thing a captured region is.
 */
class ReachableCandidatesTest {

    /**
     * Distinct values throughout, so a transposed constructor argument shows up as a wrong answer
     * rather than as the same answer by luck. The first six are the replay pathfinder's budgets and
     * nothing here reads them.
     */
    private static final PathfindingConfig CONFIG = new PathfindingConfig(
            4000, 128, 16, 256, 2, 4,
            3000, 96, 8, 64);

    /** How long a search over a grid this size may take before something is wrong. */
    private static final long ANSWER_TIMEOUT_SECONDS = 10;

    @Test
    @DisplayName("a clue in the open is reachable and one behind a wall is not")
    void aClueInTheOpenIsReachableAndOneBehindAWallIsNot() throws Exception {
        // A room and a sealed corridor beside it, sharing a Y band and nothing else - the shape the
        // coarse check used to accept, because the corridor is at the right height nearby.
        WalkableGrid scene = new WalkableGrid(
                "#######",
                "#...#.#",
                "#...#.#",
                "#...#.#",
                "#######");

        Location inTheRoom = buriedAt(3, 3);
        Location inTheCorridor = buriedAt(5, 2);

        Set<Location> reachable = answer(scene, at(1, 1), List.of(inTheRoom, inTheCorridor));

        assertThat(reachable)
                .as("the corridor shares the room's height and touches it nowhere, so a detective "
                        + "walking out from the death spot can never get to a clue buried in it")
                .containsExactly(inTheRoom);
    }

    @Test
    @DisplayName("a clue reachable only through a diagonal pinch is not reachable")
    void aClueReachableOnlyThroughADiagonalPinchIsNotReachable() throws Exception {
        Location behindThePinch = buriedAt(6, 6);

        Set<Location> reachable = answer(DIAGONAL_PINCH, at(1, 1), List.of(behindThePinch));

        assertThat(reachable)
                .as("""
                        The two rooms touch at one corner and nowhere else. A player cannot pass \
                        through a corner, so this clue is unreachable however the search is told \
                        to look at it.""")
                .isEmpty();
    }

    @Test
    @DisplayName("the 26-cell default the replay search runs on would walk that pinch")
    void theDefaultWouldWalkThatPinch() {
        // The reason the strict rule exists, stated as a test rather than as a comment: the same
        // grid, the same neighbour strategy, and only the replay pathfinder's destination-is-
        // standable validator - and the search happily squeezes through the corner.
        assertThat(reachesWithDestinationOnlyRule(DIAGONAL_PINCH, position(1, 1), position(6, 6)))
                .as("if this ever stops finding a path the pinch grid has lost its pinch, and the "
                        + "test above is passing for the wrong reason")
                .isTrue();
    }

    @Test
    @DisplayName("an origin nobody can stand at is reported as not checked, never as nothing reachable")
    void anUnstandableOriginIsNotCheckedRatherThanUnreachable() {
        WalkableGrid sealed = new WalkableGrid(
                "###",
                "#.#",
                "###");

        // The origin is inside the wall, and no standable cell lies within the endpoint scan. Every
        // search would fail for a reason that has nothing to do with the clue it was asked about.
        CompletableFuture<Set<Location>> answer =
                ReachableCandidates.filter(sealed, new Location(null, 40, 40, 40), List.of(buriedAt(1, 1)), CONFIG);

        // An empty set here would read to the caller as 'every clue is walled off' and hand the whole
        // scene to the detective on the spot - a search with nothing left to search, caused by the
        // check meant to protect it. That happened in production, so it is asserted rather than
        // described: the two answers must not be the same value.
        assertThat(answer)
                .as("an origin that cannot be stood on says nothing about any candidate")
                .isCompletedExceptionally();
        assertThatThrownBy(answer::join)
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not checked");
    }

    @Test
    @DisplayName("no candidates answers empty without searching anything")
    void noCandidatesAnswersEmpty() throws Exception {
        assertThat(answer(DIAGONAL_PINCH, at(1, 1), List.of())).isEmpty();
    }

    // ---------------------------------------------------------------- the scene and the harness

    /**
     * Two rooms meeting at exactly one corner: room A spans x 1-3 by z 1-3, room B x 4-6 by z 4-6.
     * The step from (3,3) to (4,4) has walls at (4,3) and (3,4), so it is a squeeze and not a walk.
     */
    private static final WalkableGrid DIAGONAL_PINCH = new WalkableGrid(
            "########",
            "#...####",
            "#...####",
            "#...####",
            "####...#",
            "####...#",
            "####...#",
            "########");

    private static Set<Location> answer(WalkableGrid scene, Location origin, List<Location> candidates)
            throws InterruptedException, ExecutionException, TimeoutException {
        return ReachableCandidates.filter(scene, origin, candidates, CONFIG)
                .get(ANSWER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    /** What the replay pathfinder's configuration makes of the same grid, for the contrast above. */
    private static boolean reachesWithDestinationOnlyRule(
            WalkableGrid scene, PathPosition start, PathPosition target) {
        ValidationProcessor destinationIsStandable = context -> context.getNavigationPointProvider()
                .getNavigationPoint(context.getCurrentPathPosition())
                .isTraversable();
        PathfinderConfiguration configuration = PathfinderConfiguration.builder()
                .provider(scene)
                .validationProcessors(List.of(destinationIsStandable))
                .neighborStrategy(NeighborStrategies.DIAGONAL_3D)
                .maxIterations(CONFIG.reachabilityMaxIterations())
                .maxLength(CONFIG.reachabilityMaxPathLength())
                // Synchronous: this is a comparison, not the thing under test, and blocking on the
                // engine's executor from a test thread buys nothing.
                .async(false)
                .fallback(false)
                .build();
        Pathfinder pathfinder = new AStarPathfinderFactory().createPathfinder(configuration);
        return pathfinder.findPath(start, target).resultBlocking().getPathState() == PathState.FOUND;
    }
}
