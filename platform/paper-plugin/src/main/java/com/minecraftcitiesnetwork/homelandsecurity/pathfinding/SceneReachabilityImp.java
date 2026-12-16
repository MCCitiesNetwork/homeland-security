package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.SceneReachability;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * {@link SceneReachability} over the pathetic A* engine, capturing the scene once and searching it
 * many times.
 * <p>
 * The split of work across threads is the same one {@link PatheticPathfindingServiceImp} makes and
 * for the same reason: the caller's thread does the cheap geometry, the main thread does the one
 * thing only it may do - copying chunks into snapshots - and the engine's executor runs the searches
 * over those copies, completing the returned future from there. What is different is that the whole
 * batch shares one capture. Eight clues around one death spot span almost exactly the same chunks,
 * and asking the route service eight separate questions would copy that terrain eight times over,
 * on the main thread, for one answer.
 */
public final class SceneReachabilityImp implements SceneReachability {

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<PathfindingSettings> pathfindingConfig;

    public SceneReachabilityImp(@NotNull Plugin plugin, @NotNull Supplier<PathfindingSettings> pathfindingConfigSupplier) {
        this.plugin = plugin;
        // A Supplier, not the config value: /hs reload swaps the PathfindingSettings instance, and a
        // captured value would keep serving the budgets from before the reload forever.
        this.pathfindingConfig = pathfindingConfigSupplier;
    }

    @Override
    public @NotNull CompletableFuture<Set<Location>> filterReachable(
            @NotNull Location origin,
            @NotNull Collection<Location> candidates
    ) {
        if (candidates.isEmpty()) {
            // Answered without reading the world at all: nothing was asked about, so no tick time is
            // owed. Checked before the world and the config, both of which can legitimately be
            // missing on a scene with no clues left to verify.
            return CompletableFuture.completedFuture(Set.of());
        }

        World world = origin.getWorld();
        if (world == null) {
            return couldNotCheck("the scene origin has no world");
        }

        // A candidate somewhere else is a candidate nobody walks to from here, so it is absent from
        // the answer rather than a reason to refuse the batch.
        List<Location> sameWorld = new ArrayList<>(candidates.size());
        for (Location candidate : candidates) {
            if (world.equals(candidate.getWorld())) {
                sameWorld.add(candidate);
            }
        }
        if (sameWorld.isEmpty()) {
            return CompletableFuture.completedFuture(Set.of());
        }

        PathfindingSettings config;
        try {
            config = pathfindingConfig.get();
        } catch (RuntimeException configNotLoadedYet) {
            // The getter throws until lateInit has run. A check racing startup has learnt nothing,
            // which is not the same as having found nothing.
            return couldNotCheck("the pathfinding config is not loaded yet");
        }

        List<Location> corners = new ArrayList<>(sameWorld.size() + 1);
        corners.add(origin);
        corners.addAll(sameWorld);
        ChunkRegion region = ChunkRegion.around(corners, config.reachabilityRegionPaddingBlocks());

        long chunkCount = region.chunkCount();
        if (chunkCount > config.reachabilityMaxChunksPerRequest()) {
            // Past this the scene or the padding is misconfigured, and copying that much terrain on
            // the main thread would stall the server for a search that cannot say anything useful.
            return couldNotCheck("the scene spans " + chunkCount + " chunks, over the budget of "
                    + config.reachabilityMaxChunksPerRequest());
        }

        CompletableFuture<Set<Location>> answer = new CompletableFuture<>();
        Runnable captureAndSearch = () -> captureAndSearch(world, region, origin, sameWorld, config, answer);

        if (plugin.getServer().isPrimaryThread()) {
            // Already where the snapshots must be taken; scheduling would only add a tick of delay.
            captureAndSearch.run();
        } else {
            try {
                plugin.getServer().getScheduler().runTask(plugin, captureAndSearch);
            } catch (RuntimeException pluginDisabling) {
                // The scheduler refuses tasks from a disabled plugin. A future that never completes
                // would be worse than an answer of 'not checked'.
                answer.completeExceptionally(notChecked("the plugin is shutting down"));
            }
        }
        return answer;
    }

    /**
     * Runs on the main thread: copies the region's chunks once, then hands every candidate's search
     * to the engine's executor. Only the copying needs the main thread; the searches are dispatched
     * asynchronously, so this returns after one region copy and a handful of standability lookups.
     */
    private static void captureAndSearch(
            @NotNull World world,
            @NotNull ChunkRegion region,
            @NotNull Location origin,
            @NotNull List<Location> candidates,
            @NotNull PathfindingSettings config,
            @NotNull CompletableFuture<Set<Location>> answer
    ) {
        try {
            SnapshotNavigationPointProvider captured = region.capture(world);
            ReachableCandidates.filter(captured, origin, candidates, config)
                    .whenComplete((reachable, failure) -> {
                        if (failure != null) {
                            answer.completeExceptionally(failure);
                            return;
                        }
                        answer.complete(reachable);
                    });
        } catch (RuntimeException captureFailed) {
            answer.completeExceptionally(notChecked("the scene could not be read", captureFailed));
        }
    }

    /**
     * A batch nothing could be learnt about.
     * <p>
     * Deliberately not an empty set. An empty answer means every clue is unreachable, and the caller
     * acts on that by handing all of them to the detective outright - so answering 'none' when the
     * truth is 'not checked' would empty a perfectly good crime scene into somebody's pocket over a
     * config that had not loaded yet. The future is the only channel that can tell the two apart.
     */
    private static @NotNull CompletableFuture<Set<Location>> couldNotCheck(@NotNull String reason) {
        return CompletableFuture.failedFuture(notChecked(reason));
    }

    private static @NotNull IllegalStateException notChecked(@NotNull String reason) {
        return new IllegalStateException("clue reachability was not checked because " + reason);
    }

    private static @NotNull IllegalStateException notChecked(@NotNull String reason, @NotNull Throwable cause) {
        return new IllegalStateException("clue reachability was not checked because " + reason, cause);
    }
}
