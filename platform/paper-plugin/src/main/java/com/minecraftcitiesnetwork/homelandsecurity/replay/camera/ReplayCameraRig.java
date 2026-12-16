package com.minecraftcitiesnetwork.homelandsecurity.replay.camera;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCameraSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path.PatheticCameraPathPlannerImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One replay's camera machinery: the lazy plan, the controller it produces, and the seats it hands
 * out - everything between "a viewer joined" and "that viewer rides the camera".
 * <p>
 * Planning is lazy and asynchronous on purpose. The ride is only worth authoring once somebody
 * eligible actually joins, and the replay must never wait on it: the first eligible viewer starts
 * the plan, joins the replay camera-less like everybody else, and is seated when the future lands -
 * if they are still watching. A failed plan means <em>no ride exists</em>, per the planner
 * contract: the failure is logged once, every viewer who was waiting is told once, and the replay
 * carries on exactly as it does today.
 * <p>
 * The finished controller is registered as one more stage component of the replay, so the leave
 * path ({@code hideAllFrom}) releases a leaving viewer's seat and teardown ({@code destroyAll})
 * releases them all, with no camera-specific code on either path. The join path deliberately does
 * <em>not</em> flow through the component manager - a seat is permission-gated, and this rig is
 * the only thing that hands one out.
 */
public final class ReplayCameraRig {

    private static final @NotNull String LOG_PREFIX = "ReplayCamera";

    private static final @NotNull String NO_RIDE_MESSAGE =
            "No camera ride could be planned for this replay; it plays without one";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<CameraPathSettings> cameraPathConfig;
    private final @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI;

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplayCameraSettings> cameraConfig;

    private final @NotNull ReplayTimeline timeline;

    /** Whether a player is still inside the replay - a plan can land after they walked out. */
    private final @NotNull Predicate<UUID> isViewer;

    /** Files the finished controller with the replay's components; the replay passes its manager. */
    private final @NotNull Consumer<CameraController> registrar;

    private final @NotNull CameraActorDirectory actorDirectory;

    private final @NotNull LongSupplier playheadMs;

    /** Viewers waiting for the plan in flight, in the order they asked. */
    private final @NotNull Set<UUID> pendingSeatRequests = new LinkedHashSet<>();

    private boolean planningStarted;

    private boolean planFailed;

    private @Nullable CameraControllerImp controller;

    private boolean destroyed;

    public ReplayCameraRig(
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<CameraPathSettings> cameraPathConfig,
                    @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI,
            @NotNull Supplier<ReplayCameraSettings> cameraConfig,
            @NotNull ReplayTimeline timeline,
            @NotNull Predicate<UUID> isViewer,
            @NotNull Consumer<CameraController> registrar,
            @NotNull CameraActorDirectory actorDirectory,
            @NotNull LongSupplier playheadMs
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.cameraPathConfig = cameraPathConfig;
        this.packetEventsAPI = packetEventsAPI;
        this.cameraConfig = Objects.requireNonNull(cameraConfig, "cameraConfig");
        this.timeline = Objects.requireNonNull(timeline, "timeline");
        this.isViewer = Objects.requireNonNull(isViewer, "isViewer");
        this.registrar = Objects.requireNonNull(registrar, "registrar");
        this.actorDirectory = Objects.requireNonNull(actorDirectory, "actorDirectory");
        this.playheadMs = Objects.requireNonNull(playheadMs, "playheadMs");
    }

    /**
     * The automatic seat, called for every viewer the moment they join the replay: only a holder
     * of the base camera permission, and only while the config's engage-on-join switch is on.
     * <p>
     * The permission is checked before the config is read - a replay can in principle exist before
     * the camera config has loaded, and a viewer who could never be seated should not even ask.
     */
    public void engageOnJoin(@NotNull Player viewer) {
        if (!viewer.hasPermission(ReplayCameraPermissions.CAMERA)) {
            return;
        }
        Optional<ReplayCameraSettings> config = resolveConfig();
        if (config.isEmpty() || !config.orElseThrow().engageOnJoin()) {
            return;
        }
        requestSeat(viewer);
    }

    /**
     * The camera config, empty while it has not loaded yet - the getter behind the supplier
     * throws until the config chain has run, and a replay built before that simply has no seat
     * policy to apply. Same tolerance as the command parsers give an early command.
     */
    private @NotNull Optional<ReplayCameraSettings> resolveConfig() {
        try {
            return Optional.of(cameraConfig.get());
        } catch (RuntimeException configNotLoadedYet) {
            return Optional.empty();
        }
    }

    /**
     * Asks for a seat: granted immediately when the ride exists, queued while it is being planned,
     * and answered with the no-camera message when planning already failed - the viewer was
     * promised nothing, but silence would read as a bug.
     */
    public void requestSeat(@NotNull Player viewer) {
        if (destroyed) {
            return;
        }
        CameraControllerImp readyController = controller;
        if (readyController != null) {
            seat(readyController, viewer);
            return;
        }
        if (planFailed) {
            Messages.send(viewer, MessageKeys.REPLAY_CAMERA_UNAVAILABLE);
            return;
        }
        pendingSeatRequests.add(viewer.getUniqueId());
        ensurePlanning();
    }

    /** Drives every seat along the ride; called by the replay's render tick. */
    public void tick(long playheadMs) {
        CameraControllerImp readyController = controller;
        if (readyController != null) {
            readyController.tick(playheadMs);
        }
    }

    /** The controller, empty while no ride has been planned (or none could be). */
    public @NotNull Optional<CameraController> controller() {
        return Optional.ofNullable(controller);
    }

    public boolean isSeated(@NotNull UUID viewerUniqueIdentifier) {
        CameraControllerImp readyController = controller;
        return readyController != null && readyController.getCamera(viewerUniqueIdentifier).isPresent();
    }

    /**
     * Whether this actor can be watched through right now - a body to lock the client camera to,
     * standing on stage. The command checks this to refuse honestly; the controller re-checks it
     * on the actual spectate, because the playhead keeps moving between the two.
     */
    public boolean isActorWatchable(@NotNull UUID actorUniqueIdentifier) {
        return actorDirectory.entityIdOf(actorUniqueIdentifier).isPresent()
                && actorDirectory.isOnStage(actorUniqueIdentifier);
    }

    /**
     * Puts a viewer straight back into their existing seat after a view rebuild
     * ({@code /hs replay reload}) - no message, they never conceptually left it.
     */
    public void reseat(@NotNull Player viewer) {
        CameraControllerImp readyController = controller;
        if (readyController != null) {
            readyController.showTo(viewer);
        }
    }

    /** A viewer disconnected: bookkeeping only, their session row owns the way back. */
    public void dropSeat(@NotNull UUID viewerUniqueIdentifier) {
        pendingSeatRequests.remove(viewerUniqueIdentifier);
        CameraControllerImp readyController = controller;
        if (readyController != null) {
            readyController.dropSeat(viewerUniqueIdentifier);
        }
    }

    /**
     * The replay is being torn down. The controller itself is destroyed by the component manager
     * it was registered with; this forgets it and makes sure a plan still in flight, landing after
     * the teardown, cannot seat anybody in a replay that no longer exists.
     */
    public void destroy() {
        destroyed = true;
        pendingSeatRequests.clear();
        controller = null;
    }

    private void seat(@NotNull CameraControllerImp readyController, @NotNull Player viewer) {
        if (readyController.getCamera(viewer.getUniqueId()).isPresent()) {
            return; // already riding; a repeat request earns no repeat message
        }
        readyController.showTo(viewer);
        Messages.send(viewer, MessageKeys.REPLAY_CAMERA_SEATED);
    }

    private void ensurePlanning() {
        if (planningStarted) {
            return;
        }
        planningStarted = true;

        World world = plugin.getServer().getWorld(timeline.worldUniqueIdentifier());
        if (world == null) {
            failPlanning(new IllegalStateException("The replay's world is not loaded."));
            return;
        }

        new PatheticCameraPathPlannerImp(plugin, cameraPathConfig).plan(timeline, world)
                .whenComplete((cameraPath, planFailure) -> scheduleOnMainThread(() -> {
                    if (destroyed) {
                        pendingSeatRequests.clear();
                        return;
                    }
                    if (planFailure != null) {
                        failPlanning(planFailure);
                        return;
                    }
                    if (cameraPath == null) {
                        failPlanning();
                        return;
                    }
                    CameraControllerImp builtController = new CameraControllerImp(
                            cameraPath, world, cameraConfig,
                            new BukkitCameraViewerPort(packetEventsAPI), actorDirectory, playheadMs);
                    controller = builtController;
                    registrar.accept(builtController);
                    seatPendingViewers(builtController);
                }));
    }

    private void seatPendingViewers(@NotNull CameraControllerImp readyController) {
        for (UUID pendingViewerUniqueIdentifier : List.copyOf(pendingSeatRequests)) {
            Player pendingViewer = plugin.getServer().getPlayer(pendingViewerUniqueIdentifier);
            if (pendingViewer != null && pendingViewer.isOnline()
                    && isViewer.test(pendingViewerUniqueIdentifier)) {
                seat(readyController, pendingViewer);
            }
        }
        pendingSeatRequests.clear();
    }

    /**
     * No ride exists. Logged as a warning - a planner that cannot film a timeline is worth a look
     * but breaks nothing - and told once to everyone who was waiting; the replay plays on.
     */
    private void failPlanning(@NotNull Throwable planFailure) {
        planFailed = true;
        StyledLog.warnExpected(logger, LOG_PREFIX, NO_RIDE_MESSAGE, planFailure);
        tellWaitingViewers();
    }

    /** The planner answered with no path and no failure: the same outcome, with nothing to log beside it. */
    private void failPlanning() {
        planFailed = true;
        StyledLog.warn(logger, LOG_PREFIX, NO_RIDE_MESSAGE);
        tellWaitingViewers();
    }

    private void tellWaitingViewers() {
        for (UUID pendingViewerUniqueIdentifier : List.copyOf(pendingSeatRequests)) {
            Player pendingViewer = plugin.getServer().getPlayer(pendingViewerUniqueIdentifier);
            if (pendingViewer != null && pendingViewer.isOnline()) {
                Messages.send(pendingViewer, MessageKeys.REPLAY_CAMERA_UNAVAILABLE);
            }
        }
        pendingSeatRequests.clear();
    }

    /**
     * Camera state is render state, so plan completion lands back on the main thread - and always
     * as a <em>scheduled</em> task, never inline, even when the future is already done. The
     * planner's honest failure completes synchronously inside the join flow, and handling it
     * inline would tell the viewer there is no camera before the manager has told them the replay
     * started at all.
     */
    private void scheduleOnMainThread(@NotNull Runnable task) {
        plugin.getServer().getScheduler().runTask(plugin, task);
    }
}
