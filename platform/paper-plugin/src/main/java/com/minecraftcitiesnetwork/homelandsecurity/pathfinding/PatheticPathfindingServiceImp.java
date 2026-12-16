package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import org.bukkit.plugin.Plugin;
import de.bsommerfeld.pathetic.api.pathing.NeighborStrategies;
import de.bsommerfeld.pathetic.api.pathing.Pathfinder;
import de.bsommerfeld.pathetic.api.pathing.configuration.PathfinderConfiguration;
import de.bsommerfeld.pathetic.api.pathing.processing.ValidationProcessor;
import de.bsommerfeld.pathetic.api.pathing.result.Path;
import de.bsommerfeld.pathetic.api.pathing.result.PathfinderResult;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import de.bsommerfeld.pathetic.engine.factory.AStarPathfinderFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * {@link PathfindingService} over the pathetic A* engine, shaded and relocated into this jar.
 * <p>
 * The split of work across threads is the whole design: the caller's thread does the cheap
 * geometry, the main thread does the one thing only it may do - copying chunks into
 * {@link ChunkSnapshot}s - and the engine's own executor runs the search over those snapshots,
 * completing the returned future from there. Nothing blocks anywhere; every refusal is a completed
 * empty future, per the interface's best-effort contract.
 */
public final class PatheticPathfindingServiceImp implements PathfindingService {

    /**
     * The engine stores its {@code NavigationPointProvider} but its A* expansion never consults it:
     * traversability is enforced solely by {@code ValidationProcessor}s reading the provider
     * through the evaluation context. Without this validator every neighbor is valid and the
     * "path" goes straight through walls - which is also why the deprecated no-argument
     * {@code createPathfinder()} is documented as routing through anything.
     */
    private static final @NotNull ValidationProcessor WALKABLE_POSITIONS_ONLY = context ->
            context.getNavigationPointProvider()
                    .getNavigationPoint(context.getCurrentPathPosition())
                    .isTraversable();

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<PathfindingSettings> pathfindingConfig;

    public PatheticPathfindingServiceImp(@NotNull Plugin plugin, @NotNull Supplier<PathfindingSettings> pathfindingConfigSupplier) {
        this.plugin = plugin;
        // A Supplier, not the config value: /hs reload swaps the PathfindingSettings instance, and a
        // captured value would keep serving the budgets from before the reload forever.
        this.pathfindingConfig = pathfindingConfigSupplier;
    }

    @Override
    public @NotNull CompletableFuture<List<Location>> findPath(@NotNull Location from, @NotNull Location to) {
        World world = from.getWorld();
        if (world == null || !world.equals(to.getWorld())) {
            return CompletableFuture.completedFuture(List.of());
        }

        PathfindingSettings config;
        try {
            config = pathfindingConfig.get();
        } catch (RuntimeException configNotLoadedYet) {
            // A request racing plugin startup gets "no path", not an error: the getter throws
            // IllegalStateException until lateInit has run, and the contract here is best-effort.
            return CompletableFuture.completedFuture(List.of());
        }

        // The padded bounding box around the segment, then the chunk rectangle covering it.
        ChunkRegion region = ChunkRegion.around(List.of(from, to), config.regionPaddingBlocks());

        // A ceiling over and above the padding: past it the two points or the padding are
        // misconfigured, and refusing beats stalling the main thread copying terrain for a search
        // that cannot succeed - and holding all those snapshots in memory while it fails.
        if (region.chunkCount() > config.maxChunksPerRequest()) {
            return CompletableFuture.completedFuture(List.of());
        }

        CompletableFuture<List<Location>> waypoints = new CompletableFuture<>();
        Runnable captureAndSearch = () -> captureAndSearch(world, from, to, config, region, waypoints);

        if (plugin.getServer().isPrimaryThread()) {
            // Already where the snapshots must be taken; scheduling would only add a tick of delay.
            captureAndSearch.run();
        } else {
            try {
                plugin.getServer().getScheduler().runTask(plugin, captureAndSearch);
            } catch (RuntimeException pluginDisabling) {
                // The scheduler refuses tasks from a disabled plugin. A hung future would be
                // worse than an empty answer, so refuse the request instead.
                waypoints.complete(List.of());
            }
        }
        return waypoints;
    }

    /**
     * Runs on the main thread: copies the region's chunks into snapshots, then hands the search to
     * the engine's executor. Only the copying needs the main thread; {@code async(true)} makes
     * {@code findPath} return immediately with the search running elsewhere, so this stays cheap.
     */
    private void captureAndSearch(
            @NotNull World world,
            @NotNull Location from,
            @NotNull Location to,
            @NotNull PathfindingSettings config,
            @NotNull ChunkRegion region,
            @NotNull CompletableFuture<List<Location>> waypoints
    ) {
        try {
            int maxPathLength = config.maxPathLength();
            SnapshotNavigationPointProvider provider = region.capture(world);
            PathfinderConfiguration configuration = PathfinderConfiguration.builder()
                    .provider(provider)
                    .validationProcessors(List.of(WALKABLE_POSITIONS_ONLY))
                    // The default 6-connected strategy cannot change elevation under this
                    // walkability model: a step up decomposes into a purely vertical move whose
                    // target needs solid ground exactly where the current node needs empty space.
                    // The 26-connected strategy expresses the step as one diagonal move instead,
                    // which is what makes stairs and hills pathable at all.
                    .neighborStrategy(NeighborStrategies.DIAGONAL_3D)
                    .maxIterations(config.maxIterations())
                    .maxLength(maxPathLength)
                    .async(true)
                    .fallback(true)
                    .build();

            // A pathfinder per request because the provider - and with it the captured region -
            // lives inside the configuration. The engine's executor is a lazily created shared
            // pool, so this does not spin up threads per request.
            Pathfinder pathfinder = new AStarPathfinderFactory().createPathfinder(configuration);

            // The endpoints are reconstructed positions, not recorded ones: a melee offset can
            // land half a block inside a wall, a shot origin hangs in the air. A search whose
            // start or target cell is untraversable fails instantly - and the caller's silent
            // straight-line fallback is exactly the through-the-wall walk this service exists to
            // prevent. So both ends snap to the nearest standable cell first.
            Optional<PathPosition> start = StandableCells.nearest(provider,
                    from.getBlockX(), from.getBlockY(), from.getBlockZ(),
                    config.endpointScanUpBlocks(), config.endpointScanDownBlocks());
            Optional<PathPosition> target = StandableCells.nearest(provider,
                    to.getBlockX(), to.getBlockY(), to.getBlockZ(),
                    config.endpointScanUpBlocks(), config.endpointScanDownBlocks());
            if (start.isEmpty() || target.isEmpty()) {
                waypoints.complete(List.of());
                return;
            }

            // The engine guarantees exactly one of these fires, off the main thread, keyed on the
            // terminal state: ifPresent for FOUND and FALLBACK, orElse for the failure states,
            // exceptionally if the search itself died. Every branch completes the future - a
            // request that never answers would leave the replay track waiting forever.
            pathfinder.findPath(start.orElseThrow(), target.orElseThrow())
                    .ifPresent(result -> waypoints.complete(toWaypoints(result, world, maxPathLength)))
                    .orElse(_ -> waypoints.complete(List.of()))
                    .exceptionally(_ -> waypoints.complete(List.of()));
        } catch (RuntimeException captureFailed) {
            // Snapshot capture or engine construction failed; the contract is an empty answer,
            // never an exceptional future.
            waypoints.complete(List.of());
        }
    }

    /**
     * A successful result's positions as block-center locations, or empty for anything less.
     * FALLBACK also arrives here via {@code ifPresent}, but a fallback path ends wherever the
     * search gave up rather than at the target - walking an actor along it would strand them.
     */
    private static @NotNull List<Location> toWaypoints(
            @NotNull PathfinderResult result,
            @NotNull World world,
            int maxPathLength
    ) {
        if (!result.successful()) {
            return List.of();
        }
        Path path = result.getPath();
        // The engine's maxLength already bounds the search, but its meaning is the engine's own;
        // this check is the config's promise made literal - never hand back more waypoints than
        // max-path-length says a caller is willing to take.
        if (path.length() > maxPathLength) {
            return List.of();
        }
        List<Location> waypoints = new ArrayList<>(path.length());
        for (PathPosition position : path) {
            waypoints.add(new Location(
                    world,
                    position.getFlooredX() + 0.5,
                    position.getFlooredY(),
                    position.getFlooredZ() + 0.5));
        }
        return waypoints;
    }
}
