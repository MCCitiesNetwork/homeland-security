package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.Pathfinder;
import de.bsommerfeld.pathetic.api.pathing.configuration.PathfinderConfiguration;
import de.bsommerfeld.pathetic.api.pathing.result.PathState;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import de.bsommerfeld.pathetic.engine.factory.AStarPathfinderFactory;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Which of a batch of spots can be walked to from one origin, over one already-captured region.
 * <p>
 * One region, one pathfinder, one search per candidate. The pathfinder is built once because the
 * captured region lives inside its configuration and every candidate is being asked about the same
 * region; the engine keeps a search's open and closed sets on the call stack, so the shared instance
 * runs them concurrently on its own executor without any of them seeing another's state.
 * <p>
 * Knows nothing about worlds, plugins or chunks - it is handed cells and block coordinates - which is
 * what lets the whole reachability rule be tested against a scripted grid with no server running.
 */
final class ReachableCandidates {

    private ReachableCandidates() {
    }

    /**
     * The candidates a player could walk to from the origin.
     *
     * @param region     the captured cells every search reads
     * @param origin     where the walk starts; snapped to standable ground first
     * @param candidates the spots being asked about, all in the region's world
     * @return the reachable ones, as the very {@link Location} objects that were passed in - the
     *         caller matches its own placements against them. Completes off the calling thread once
     *         the last search answers. A candidate that could not be reached, or could not be judged,
     *         is simply absent; the one failure that is reported as a failure is an origin nothing
     *         can stand on, because that says nothing about any candidate at all.
     */
    static @NotNull CompletableFuture<Set<Location>> filter(
            @NotNull NavigationPointProvider region,
            @NotNull Location origin,
            @NotNull Collection<Location> candidates,
            @NotNull PathfindingSettings config
    ) {
        if (candidates.isEmpty()) {
            return CompletableFuture.completedFuture(Set.of());
        }

        Optional<PathPosition> start = StandableCells.nearest(
                region,
                origin.getBlockX(), origin.getBlockY(), origin.getBlockZ(),
                config.endpointScanUpBlocks(), config.endpointScanDownBlocks());
        if (start.isEmpty()) {
            // Nothing stands at the origin: it is inside terrain, or the region around it was never
            // generated. Every search would then fail for a reason that has nothing to do with the
            // clue it was asked about - so this is 'not checked', not 'none reachable'. Answering an
            // empty set here reads to the caller as every clue being walled off and hands the whole
            // scene to the detective, which is the one outcome this check exists to prevent.
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "clue reachability was not checked because nothing stands at the scene origin "
                            + origin.getBlockX() + ", " + origin.getBlockY() + ", " + origin.getBlockZ()));
        }

        Pathfinder pathfinder = new AStarPathfinderFactory().createPathfinder(configuration(region, config));

        List<CompletableFuture<Optional<Location>>> answers = new ArrayList<>(candidates.size());
        for (Location candidate : candidates) {
            answers.add(reaches(pathfinder, region, start.orElseThrow(), candidate, config));
        }

        // handle, not thenApply: allOf reports the first failure, and one search that died must cost
        // its own candidate rather than the whole batch's answer.
        return CompletableFuture.allOf(answers.toArray(CompletableFuture[]::new))
                .handle((_, _) -> collect(answers));
    }

    /**
     * The search configuration every candidate is judged by.
     * <p>
     * {@code fallback(false)} because a fallback path ends at whichever node the search liked best
     * rather than at the target: for the replay actors that is a route worth walking, and here it
     * would be a clue reported reachable because the search got close to it.
     */
    private static @NotNull PathfinderConfiguration configuration(
            @NotNull NavigationPointProvider region,
            @NotNull PathfindingSettings config
    ) {
        return PathfinderConfiguration.builder()
                .provider(region)
                .validationProcessors(List.of(PlayerStepRule.INSTANCE))
                // The 26-cell strategy is what makes elevation change expressible at all under this
                // walkability model - a purely vertical move needs solid ground exactly where the
                // cell it leaves needs empty space. PlayerStepRule is what takes back the moves the
                // strategy offers and a player does not have.
                .neighborStrategy(NeighborStrategies.DIAGONAL_3D)
                .maxIterations(config.reachabilityMaxIterations())
                .maxLength(config.reachabilityMaxPathLength())
                .async(true)
                .fallback(false)
                .build();
    }

    /**
     * One candidate's answer: the candidate itself when a walk reaches it, empty when it does not.
     * Never an exceptional completion - the batch waits on all of these, so one that failed to
     * complete would hang the whole check.
     */
    private static @NotNull CompletableFuture<Optional<Location>> reaches(
            @NotNull Pathfinder pathfinder,
            @NotNull NavigationPointProvider region,
            @NotNull PathPosition start,
            @NotNull Location candidate,
            @NotNull PathfindingSettings config
    ) {
        CompletableFuture<Optional<Location>> answer = new CompletableFuture<>();

        // A clue is buried inside its block, so the cell a detective would occupy is the standable
        // one above it - which is where the top-down snap lands, the block itself being solid.
        Optional<PathPosition> target = StandableCells.nearest(
                region,
                candidate.getBlockX(), candidate.getBlockY(), candidate.getBlockZ(),
                config.endpointScanUpBlocks(), config.endpointScanDownBlocks());
        if (target.isEmpty()) {
            answer.complete(Optional.empty());
            return answer;
        }

        try {
            // Exactly one of these fires, off the calling thread, keyed on the terminal state.
            // FOUND is checked explicitly because ifPresent also fires for FALLBACK, whatever the
            // configuration asked for - and a fallback has not reached the candidate.
            pathfinder.findPath(start, target.orElseThrow())
                    .ifPresent(result -> answer.complete(
                            result.getPathState() == PathState.FOUND ? Optional.of(candidate) : Optional.empty()))
                    .orElse(_ -> answer.complete(Optional.empty()))
                    .exceptionally(_ -> answer.complete(Optional.empty()));
        } catch (RuntimeException searchRefused) {
            answer.complete(Optional.empty());
        }
        return answer;
    }

    /** The candidates whose searches said yes, in the order they were asked about. */
    private static @NotNull Set<Location> collect(@NotNull List<CompletableFuture<Optional<Location>>> answers) {
        Set<Location> reachable = new LinkedHashSet<>();
        for (CompletableFuture<Optional<Location>> answer : answers) {
            completedValue(answer).ifPresent(reachable::add);
        }
        return reachable;
    }

    /** One answer's value, or empty when it has none - every caller is past {@code allOf}. */
    private static @NotNull Optional<Location> completedValue(@NotNull CompletableFuture<Optional<Location>> answer) {
        try {
            return answer.getNow(Optional.empty());
        } catch (RuntimeException neverAnswered) {
            return Optional.empty();
        }
    }
}
