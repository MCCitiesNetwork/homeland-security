package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraFrame;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPath;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPathPlanner;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.CameraPathConfig;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * {@link CameraPathPlanner} over the pathetic A* engine, in four phases:
 * <ol>
 *     <li><b>Compose</b> - {@link CameraShotList}: one ideal shot per interval, camera behind the
 *     victim watching whoever attacks next, every target change already smoothed into a glide.</li>
 *     <li><b>Sight</b> - {@link CameraSightAdjuster}: every shot moved, if it must be, to a spot
 *     that can actually see its focus through the captured world.</li>
 *     <li><b>Route</b> - {@link CameraDetourRouter}: every straight ride between shots that would
 *     cut through a forbidden block replaced by a flown detour.</li>
 *     <li><b>Build</b> - the vouched-for samples become {@link CameraFrame}s, each narrating its
 *     own moment, and a {@link CameraPathImp} carrying the spline and the eased rotation.</li>
 * </ol>
 * The thread split is the same one every world-reading search in this plugin makes: the main
 * thread does the one thing only it may do - copying the region's chunks into snapshots, inside a
 * budget - and everything else runs off it, completing the future from there.
 * <p>
 * Failure is part of the contract, not an accident: a config not loaded yet, a world that is not
 * the timeline's, a capture over budget, no sighted shot anywhere, an unroutable segment - each
 * fails the future with its reason, and the caller shows the replay without a camera.
 */
public final class PatheticCameraPathPlannerImp implements CameraPathPlanner {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Supplier<CameraPathConfig> cameraPathConfig;

    public PatheticCameraPathPlannerImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        // A Supplier, not the config value: /hs reload swaps the CameraPathConfig instance, and a
        // captured value would keep framing every ride with the dials from before the reload.
        this.cameraPathConfig = plugin::getCameraPathConfig;
    }

    @Override
    public @NotNull CompletableFuture<CameraPath> plan(@NotNull ReplayTimeline timeline, @NotNull World world) {
        Objects.requireNonNull(timeline, "timeline");
        Objects.requireNonNull(world, "world");

        if (timeline.getTracks().isEmpty()) {
            return noRide("the timeline has no tracks to film");
        }
        if (!world.getUID().equals(timeline.getWorldUniqueIdentifier())) {
            return noRide("the world " + world.getName() + " is not the timeline's world");
        }

        CameraPathConfig config;
        try {
            // Read once per plan, so one ride is framed by one consistent set of dials even if
            // /hs reload lands mid-plan; the next plan reads the fresh instance.
            config = cameraPathConfig.get();
        } catch (RuntimeException configNotLoadedYet) {
            return noRide("the camera path config is not loaded yet");
        }

        // Padding must cover everywhere the camera may stray from the actors: the follow distance
        // itself (the orbit hunt stays inside it), the post-death drift, and the configured slack
        // for detours around obstacles.
        int paddingBlocks = (int) Math.ceil(config.followDistanceBlocks() + config.postDeathPullBackBlocks())
                + config.capturePaddingBlocks();
        CameraCaptureRegion region = CameraCaptureRegion.around(timeline, paddingBlocks);
        long chunkCount = region.chunkCount();
        if (chunkCount > config.captureMaxChunks()) {
            return noRide("the fight spans " + chunkCount + " chunks, over the camera budget of "
                    + config.captureMaxChunks());
        }

        CompletableFuture<CameraPath> answer = new CompletableFuture<>();
        Runnable captureThenCompose = () -> {
            try {
                SnapshotCameraCells cells = region.capture(world, config.seeThroughLeaves());
                // The capture was the main thread's whole contribution; the future must complete
                // off it, so the compose - and any detour searches it blocks on - runs elsewhere.
                CompletableFuture.runAsync(() -> compose(timeline, world, cells, config, answer));
            } catch (RuntimeException captureFailed) {
                answer.completeExceptionally(notPlanned("the world could not be read: "
                        + captureFailed.getMessage()));
            }
        };

        if (plugin.getServer().isPrimaryThread()) {
            // Already where the snapshots must be taken; scheduling would only add a tick of delay.
            captureThenCompose.run();
        } else {
            try {
                plugin.getServer().getScheduler().runTask(plugin, captureThenCompose);
            } catch (RuntimeException pluginDisabling) {
                // The scheduler refuses tasks from a disabled plugin. A hung future would be worse
                // than an honest refusal.
                answer.completeExceptionally(notPlanned("the plugin is shutting down"));
            }
        }
        return answer;
    }

    /** Runs off the main thread: the three planning phases over the captured cells, then the build. */
    private static void compose(
            @NotNull ReplayTimeline timeline,
            @NotNull World world,
            @NotNull SnapshotCameraCells cells,
            @NotNull CameraPathConfig config,
            @NotNull CompletableFuture<CameraPath> answer
    ) {
        try {
            ReplayActorTrack deathTrack = findDeathTrack(timeline);
            ReplayActorTrack victimTrack = deathTrack != null ? deathTrack : timeline.getTracks().getFirst();
            // Clamped into the playable range the same way the replay clamps it: the timeline
            // factory's strict-ascending nudge can push the DEATH keyframe past the duration.
            long deathMomentMs = Math.min(
                    deathTrack != null ? findDeathMomentMs(deathTrack) : timeline.getDurationMs(),
                    timeline.getDurationMs());

            List<CameraSample> ideal = CameraShotList.compose(timeline, victimTrack, deathMomentMs, config);
            List<CameraSample> sighted = CameraSightAdjuster.adjust(ideal, victimTrack, cells, config);
            if (sighted.isEmpty()) {
                answer.completeExceptionally(notPlanned(
                        "no moment of the fight offers the camera a clear line of sight"));
                return;
            }
            List<CameraSample> routed = CameraDetourRouter.withDetours(sighted, cells, config);

            List<CameraFrame> frames = new ArrayList<>(routed.size());
            for (CameraSample sample : routed) {
                frames.add(CameraFrameImp.describing(sample, world));
            }
            answer.complete(new CameraPathImp(
                    frames, config.splineTension(), config.maxTurnRateDegreesPerSecond()));
        } catch (RuntimeException planningFailed) {
            answer.completeExceptionally(planningFailed);
        }
    }

    /**
     * The track carrying the {@link ReplayKeyframeEffect#DEATH} keyframe - the victim's. The same
     * rule the murder replay applies, copied rather than shared: the replay's copy is private to a
     * class this planner must not depend on, and the rule is two loops.
     */
    private static @Nullable ReplayActorTrack findDeathTrack(@NotNull ReplayTimeline timeline) {
        for (ReplayActorTrack track : timeline.getTracks()) {
            for (ReplayKeyframe keyframe : track.getKeyframes()) {
                if (keyframe.getEffects().contains(ReplayKeyframeEffect.DEATH)) {
                    return track;
                }
            }
        }
        return null;
    }

    private static long findDeathMomentMs(@NotNull ReplayActorTrack deathTrack) {
        for (ReplayKeyframe keyframe : deathTrack.getKeyframes()) {
            if (keyframe.getEffects().contains(ReplayKeyframeEffect.DEATH)) {
                return keyframe.getTimeMs();
            }
        }
        throw new IllegalArgumentException("The given track carries no DEATH keyframe.");
    }

    private static @NotNull CompletableFuture<CameraPath> noRide(@NotNull String reason) {
        return CompletableFuture.failedFuture(notPlanned(reason));
    }

    private static @NotNull IllegalStateException notPlanned(@NotNull String reason) {
        return new IllegalStateException("no camera ride was planned because " + reason);
    }
}
