package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.Pathfinder;
import de.bsommerfeld.pathetic.api.pathing.configuration.PathfinderConfiguration;
import de.bsommerfeld.pathetic.api.pathing.result.PathState;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import de.bsommerfeld.pathetic.engine.factory.AStarPathfinderFactory;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The third phase of a plan: the ride between shots. Consecutive shots are usually a straight
 * glide apart; when the straight segment would cut through anything a camera may not pass - a
 * wall, a slab, a shut trapdoor - the segment is rerouted through the pathetic A* engine over the
 * same captured cells, flying: no ground, all three axes, {@link CameraFlightRule} keeping it out
 * of forbidden cells and off clipped corners.
 * <p>
 * The route's cells become travel moments spread evenly across the segment's clock time, each
 * looking along the route at the next - a camera detouring around cover watches where it is going,
 * and the turn back onto the action is the rotation smoothing's job. Their count is capped by the
 * segment's own milliseconds so inserted moments always have distinct instants.
 * <p>
 * A segment the engine cannot route fails the whole plan, by design: the two honest options were a
 * ride that clips through the obstacle or a cut that teleports past it, and both are the exact
 * things this planner exists to never do.
 */
final class CameraDetourRouter {

    /**
     * How long one detour search may take before the plan gives up on it. The engine answers in
     * milliseconds on regions this size; a search still silent after this is a search that died.
     */
    private static final long SEARCH_TIMEOUT_SECONDS = 30L;

    private CameraDetourRouter() {
    }

    /**
     * The samples with every blocked straight segment replaced by a routed one.
     *
     * @throws IllegalStateException when a blocked segment cannot be routed, naming the segment
     */
    static @NotNull List<CameraSample> withDetours(
            @NotNull List<CameraSample> samples,
            @NotNull CameraCells cells,
            @NotNull CameraPathSettings config
    ) {
        if (samples.size() < 2) {
            return samples;
        }
        List<CameraSample> withDetours = new ArrayList<>(samples.size());
        withDetours.add(samples.getFirst());
        for (int index = 1; index < samples.size(); index++) {
            CameraSample from = samples.get(index - 1);
            CameraSample to = samples.get(index);
            if (!CameraSightLine.clear(cells, from.position(), to.position())) {
                withDetours.addAll(travelMoments(from, to, route(from, to, cells, config)));
            }
            withDetours.add(to);
        }
        return withDetours;
    }

    /**
     * The routed cells between two shots, endpoints included, as the engine found them. Blocking
     * is fine here: this runs inside the plan's own off-main compose, and the engine searches on
     * its own executor either way.
     */
    private static @NotNull List<PathPosition> route(
            @NotNull CameraSample from,
            @NotNull CameraSample to,
            @NotNull CameraCells cells,
            @NotNull CameraPathSettings config
    ) {
        PathfinderConfiguration configuration = PathfinderConfiguration.builder()
                .provider(cells)
                .validationProcessors(List.of(CameraFlightRule.INSTANCE))
                // All 26 neighbours: the camera flies, so every direction is a real option and the
                // flight rule takes back the corner cuts a point can make and a picture cannot.
                .neighborStrategy(NeighborStrategies.DIAGONAL_3D)
                .maxIterations(config.detourMaxIterations())
                .maxLength(config.detourMaxLength())
                .async(true)
                // A fallback path ends wherever the search liked best rather than at the next
                // shot; riding it would strand the camera mid-air, so only FOUND counts.
                .fallback(false)
                .build();
        Pathfinder pathfinder = new AStarPathfinderFactory().createPathfinder(configuration);

        PathPosition start = PathPosition.of(
                from.position().blockX(), from.position().blockY(), from.position().blockZ());
        PathPosition target = PathPosition.of(
                to.position().blockX(), to.position().blockY(), to.position().blockZ());

        CompletableFuture<List<PathPosition>> answer = new CompletableFuture<>();
        // Exactly one of these fires, keyed on the terminal state; every branch completes the
        // future, because a search that never answers would hang the whole plan.
        pathfinder.findPath(start, target)
                .ifPresent(result -> {
                    if (result.getPathState() != PathState.FOUND) {
                        answer.complete(List.of());
                        return;
                    }
                    List<PathPosition> positions = new ArrayList<>();
                    result.getPath().forEach(positions::add);
                    answer.complete(positions);
                })
                .orElse(_ -> answer.complete(List.of()))
                .exceptionally(_ -> answer.complete(List.of()));

        List<PathPosition> routed = awaitRoute(answer, from, to);
        if (routed.isEmpty()) {
            throw noRoute(from, to, "the search found no way around");
        }
        return routed;
    }

    private static @NotNull List<PathPosition> awaitRoute(
            @NotNull CompletableFuture<List<PathPosition>> answer,
            @NotNull CameraSample from,
            @NotNull CameraSample to
    ) {
        try {
            return answer.get(SEARCH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw noRoute(from, to, "the plan was interrupted mid-search");
        } catch (ExecutionException | TimeoutException searchDied) {
            throw noRoute(from, to, "the search did not answer");
        }
    }

    private static @NotNull IllegalStateException noRoute(
            @NotNull CameraSample from,
            @NotNull CameraSample to,
            @NotNull String reason
    ) {
        return new IllegalStateException("no camera ride exists between the shots at "
                + from.timeMs() + " ms and " + to.timeMs() + " ms: " + reason);
    }

    /**
     * The route's interior cells as travel moments: centred in their cells, spread evenly across
     * the segment's time, each watching the next stop and the last watching the shot it arrives
     * at. Subsampled evenly when the route holds more cells than the segment has milliseconds to
     * give each its own instant.
     */
    private static @NotNull List<CameraSample> travelMoments(
            @NotNull CameraSample from,
            @NotNull CameraSample to,
            @NotNull List<PathPosition> route
    ) {
        List<CameraPoint> stops = new ArrayList<>();
        for (int index = 1; index < route.size() - 1; index++) {
            PathPosition cell = route.get(index);
            stops.add(new CameraPoint(
                    cell.getFlooredX() + 0.5D,
                    cell.getFlooredY() + 0.5D,
                    cell.getFlooredZ() + 0.5D));
        }
        long segmentMs = to.timeMs() - from.timeMs();
        int maxStops = (int) Math.max(0L, Math.min(stops.size(), segmentMs - 1L));
        if (maxStops < stops.size()) {
            List<CameraPoint> subsampled = new ArrayList<>(maxStops);
            for (int index = 1; index <= maxStops; index++) {
                subsampled.add(stops.get(index * stops.size() / (maxStops + 1)));
            }
            stops = subsampled;
        }

        List<CameraSample> moments = new ArrayList<>(stops.size());
        for (int index = 0; index < stops.size(); index++) {
            long timeMs = from.timeMs() + segmentMs * (index + 1) / (stops.size() + 1);
            CameraPoint watching = index + 1 < stops.size() ? stops.get(index + 1) : to.position();
            moments.add(new CameraSample(
                    timeMs, stops.get(index), watching, Optional.empty(), CameraSample.Kind.TRAVEL, false));
        }
        // Belt and braces against rounding collisions at tiny segments: a moment that landed on
        // its neighbour's instant is dropped rather than allowed to break the strict ascent the
        // path is built on.
        List<CameraSample> distinct = new ArrayList<>(moments.size());
        long lastTimeMs = from.timeMs();
        for (CameraSample moment : moments) {
            if (moment.timeMs() > lastTimeMs && moment.timeMs() < to.timeMs()) {
                distinct.add(moment);
                lastTimeMs = moment.timeMs();
            }
        }
        return distinct;
    }
}
