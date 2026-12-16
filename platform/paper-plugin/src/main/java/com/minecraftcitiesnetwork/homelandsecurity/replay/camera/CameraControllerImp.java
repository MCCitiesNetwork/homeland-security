package com.minecraftcitiesnetwork.homelandsecurity.replay.camera;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraPath;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.OwnedCamera;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCameraSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.Collection;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Default {@link CameraController}: one shared ride, one seat per viewer.
 * <p>
 * Every world-facing effect goes through the {@link CameraViewerPort}, so everything decided here -
 * who moves this tick, which pose applies, when a spectate has to end - is plain bookkeeping a test
 * can run without a server. The three per-viewer modes are exactly the interface's three:
 * <ul>
 *     <li><b>Riding</b> - the default. Every tick teleports the viewer to the path's pose for the
 *     playhead and writes that pose into their camera.</li>
 *     <li><b>Freecam</b> - the viewer flies themselves. The tick stops moving them and instead
 *     reads where they actually flew <em>into</em> their camera, so the object never stops knowing
 *     where the shot is; {@link #lockToPath} snaps them back onto the ride.</li>
 *     <li><b>Spectating</b> - the client camera is locked to an actor's entity and follows it on
 *     its own. The tick leaves the viewer's body alone and keeps their camera honest with the
 *     actor's position, and ends the spectate itself the moment the actor leaves the stage - a
 *     despawned body is nothing to stare through.</li>
 * </ul>
 * A seat parks the viewer's location and gamemode when it is taken and restores exactly that on
 * {@link #hideFrom} - the way back is the seat's own business, and the replay manager's session
 * restore then puts the viewer back where they stood before the whole replay, in that order.
 */
public class CameraControllerImp implements CameraController {

    /** Same construction as the camera's own key: no plugin instance required, tests included. */
    private static final @NotNull NamespacedKey KEY =
            Objects.requireNonNull(NamespacedKey.fromString("homelandsecurity:replay_camera_controller"));

    private final @NotNull UUID uniqueIdentifier = UUID.randomUUID();

    private final @NotNull CameraPath path;

    /** The world the ride plays out in - poses are numbers, a teleport needs a place. */
    private final @NotNull World world;

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplayCameraSettings> cameraConfig;

    private final @NotNull CameraViewerPort viewerPort;

    private final @NotNull CameraActorDirectory actorDirectory;

    /**
     * The replay's playhead, read live. {@link #tick} is handed the playhead it renders, but a seat
     * can be taken and a freecam ended <em>between</em> ticks, and both must land on the pose the
     * ride is at right now rather than the pose of some remembered frame.
     */
    private final @NotNull LongSupplier playheadMs;

    /**
     * One seat per viewer, in seating order. Main-thread only, like every render structure: seats
     * are taken on join, moved on tick and released on leave, all inside the server's own thread.
     */
    private final @NotNull Map<UUID, Seat> seatsByViewer = new LinkedHashMap<>();

    /** Everything one viewer's seat must remember to move them every tick and hand them back. */
    private static final class Seat {

        private final @NotNull Player viewer;
        private final @NotNull OwnedCameraImp<UUID> camera;
        private final @NotNull Location parkedLocation;
        private final @NotNull GameMode parkedGameMode;

        private boolean freecam;
        private @Nullable UUID spectatedActorUniqueIdentifier;

        private Seat(
                @NotNull Player viewer,
                @NotNull OwnedCameraImp<UUID> camera,
                @NotNull Location parkedLocation,
                @NotNull GameMode parkedGameMode
        ) {
            this.viewer = viewer;
            this.camera = camera;
            this.parkedLocation = parkedLocation;
            this.parkedGameMode = parkedGameMode;
        }
    }

    public CameraControllerImp(
            @NotNull CameraPath path,
            @NotNull World world,
            @NotNull Supplier<ReplayCameraSettings> cameraConfig,
            @NotNull CameraViewerPort viewerPort,
            @NotNull CameraActorDirectory actorDirectory,
            @NotNull LongSupplier playheadMs
    ) {
        this.path = Objects.requireNonNull(path, "path");
        this.world = Objects.requireNonNull(world, "world");
        this.cameraConfig = Objects.requireNonNull(cameraConfig, "cameraConfig");
        this.viewerPort = Objects.requireNonNull(viewerPort, "viewerPort");
        this.actorDirectory = Objects.requireNonNull(actorDirectory, "actorDirectory");
        this.playheadMs = Objects.requireNonNull(playheadMs, "playheadMs");
    }

    @Override
    public @NotNull CameraPath path() {
        return path;
    }

    /**
     * Seats the viewer behind their own camera: parks where they stand and what mode they are in,
     * switches them to the configured camera gamemode, and moves them onto the ride at the pose it
     * is at right now. Showing twice is a no-op, per the stage-component contract.
     */
    @Override
    public void showTo(@NotNull Player viewer) {
        UUID viewerUniqueIdentifier = viewer.getUniqueId();
        if (seatsByViewer.containsKey(viewerUniqueIdentifier)) {
            return;
        }

        // Parked before anything changes, so the way back is exactly the state the seat found.
        Location parkedLocation = viewerPort.locationOf(viewer).clone();
        GameMode parkedGameMode = viewerPort.gameModeOf(viewer);

        Location ridePose = poseLocation(path.poseAt(playheadMs.getAsLong()));
        OwnedCameraImp<UUID> camera =
                new OwnedCameraImp<>(viewerUniqueIdentifier, ridePose, focusAhead(ridePose));
        camera.showTo(viewer);
        seatsByViewer.put(viewerUniqueIdentifier, new Seat(viewer, camera, parkedLocation, parkedGameMode));

        viewerPort.setGameMode(viewer, cameraConfig.get().cameraGameMode());
        viewerPort.teleport(viewer, ridePose);
    }

    /** Releases the seat and hands back everything it parked. Hiding a non-viewer is a no-op. */
    @Override
    public void hideFrom(@NotNull Player viewer) {
        Seat seat = seatsByViewer.remove(viewer.getUniqueId());
        if (seat != null) {
            restore(seat);
        }
    }

    @Override
    public void tick(long playheadMs) {
        Location ridePose = poseLocation(path.poseAt(playheadMs));
        for (Seat seat : List.copyOf(seatsByViewer.values())) {
            if (!seat.viewer.isOnline()) {
                continue; // the disconnect path drops the seat; a dead client gets nothing
            }
            if (seat.spectatedActorUniqueIdentifier != null) {
                tickSpectating(seat, ridePose);
                continue;
            }
            if (seat.freecam) {
                // Not moved - that is the point of freecam - but the camera keeps tracking them.
                pointCameraAt(seat, viewerPort.locationOf(seat.viewer));
                continue;
            }
            viewerPort.teleport(seat.viewer, ridePose);
            pointCameraAt(seat, ridePose);
        }
    }

    /**
     * A spectating seat: the client follows the actor's entity on its own, so the body is left
     * alone and only the camera bookkeeping moves - unless the actor has left the stage, in which
     * case the spectate ends by itself, back onto the ride.
     */
    private void tickSpectating(@NotNull Seat seat, @NotNull Location ridePose) {
        UUID actorUniqueIdentifier = Objects.requireNonNull(seat.spectatedActorUniqueIdentifier);
        if (!actorDirectory.isOnStage(actorUniqueIdentifier)) {
            seat.spectatedActorUniqueIdentifier = null;
            viewerPort.watchThroughSelf(seat.viewer);
            viewerPort.setGameMode(seat.viewer, cameraConfig.get().cameraGameMode());
            viewerPort.teleport(seat.viewer, ridePose);
            pointCameraAt(seat, ridePose);
            viewerPort.notifySpectateEnded(seat.viewer);
            return;
        }
        Optional<Location> actorLocation = actorDirectory.locationOf(actorUniqueIdentifier);
        if (actorLocation.isPresent()) {
            pointCameraAt(seat, actorLocation.orElseThrow());
        }
    }

    @Override
    public @NotNull Optional<OwnedCamera<UUID>> getCamera(@NotNull UUID viewerUniqueIdentifier) {
        Seat seat = seatsByViewer.get(viewerUniqueIdentifier);
        return seat == null ? Optional.empty() : Optional.of(seat.camera);
    }

    @Override
    public boolean isFreecam(@NotNull UUID viewerUniqueIdentifier) {
        Seat seat = seatsByViewer.get(viewerUniqueIdentifier);
        return seat != null && seat.freecam;
    }

    @Override
    public void freecam(@NotNull Player viewer) {
        Seat seat = seatsByViewer.get(viewer.getUniqueId());
        if (seat == null) {
            return;
        }
        if (seat.spectatedActorUniqueIdentifier != null) {
            // Out of the actor's eyes first: freecam flies the viewer's own camera.
            seat.spectatedActorUniqueIdentifier = null;
            viewerPort.watchThroughSelf(viewer);
            viewerPort.setGameMode(viewer, cameraConfig.get().cameraGameMode());
        }
        seat.freecam = true;
    }

    @Override
    public void lockToPath(@NotNull Player viewer) {
        Seat seat = seatsByViewer.get(viewer.getUniqueId());
        if (seat == null) {
            return;
        }
        if (seat.spectatedActorUniqueIdentifier != null) {
            seat.spectatedActorUniqueIdentifier = null;
            viewerPort.watchThroughSelf(viewer);
            viewerPort.setGameMode(viewer, cameraConfig.get().cameraGameMode());
        }
        seat.freecam = false;
        // The pose the ride is at right now - not where the seat left it however long ago.
        Location ridePose = poseLocation(path.poseAt(playheadMs.getAsLong()));
        viewerPort.teleport(viewer, ridePose);
        pointCameraAt(seat, ridePose);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Watchability is re-checked here rather than trusted from the caller: the actor was on stage
     * when the command was typed, and the playhead has kept moving since. An actor that cannot be
     * watched right now - no body, or off stage - leaves the seat exactly as it was.
     */
    @Override
    public void spectate(@NotNull Player viewer, @NotNull UUID actorUniqueIdentifier) {
        Seat seat = seatsByViewer.get(viewer.getUniqueId());
        if (seat == null) {
            return;
        }
        OptionalInt entityId = actorDirectory.entityIdOf(actorUniqueIdentifier);
        if (entityId.isEmpty() || !actorDirectory.isOnStage(actorUniqueIdentifier)) {
            return;
        }
        seat.freecam = false;
        seat.spectatedActorUniqueIdentifier = actorUniqueIdentifier;
        // The client only follows a camera entity while in spectator mode, whatever the seat's
        // configured mode is; lockToPath puts the configured mode back.
        viewerPort.setGameMode(viewer, GameMode.SPECTATOR);
        viewerPort.watchThroughEntity(viewer, entityId.getAsInt());
    }

    @Override
    public void stopSpectating(@NotNull Player viewer) {
        Seat seat = seatsByViewer.get(viewer.getUniqueId());
        if (seat == null) {
            return;
        }
        lockToPath(viewer);
    }

    @Override
    public @NotNull Optional<UUID> getSpectatedActor(@NotNull UUID viewerUniqueIdentifier) {
        Seat seat = seatsByViewer.get(viewerUniqueIdentifier);
        return seat == null ? Optional.empty() : Optional.ofNullable(seat.spectatedActorUniqueIdentifier);
    }

    /**
     * Drops a disconnected viewer's seat without touching them - there is no client left to
     * restore. Their replay session row already remembers everything the join-side restore needs.
     */
    public void dropSeat(@NotNull UUID viewerUniqueIdentifier) {
        Seat seat = seatsByViewer.remove(viewerUniqueIdentifier);
        if (seat != null) {
            seat.camera.destroy();
        }
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull Collection<UUID> viewers() {
        return List.copyOf(seatsByViewer.keySet());
    }

    @Override
    public void destroy() {
        for (Seat seat : List.copyOf(seatsByViewer.values())) {
            if (seat.viewer.isOnline()) {
                restore(seat);
            } else {
                seat.camera.destroy();
            }
        }
        seatsByViewer.clear();
    }

    @Override
    public @NotNull NamespacedKey namespaceKey() {
        return KEY;
    }

    @Override
    public @NotNull Component name() {
        return Component.text("Replay camera controller");
    }

    @Override
    public @NotNull Component description() {
        return Component.text("Drives every seated viewer's camera along the replay's precalculated ride.");
    }

    /** Everything a released seat owes its viewer: their own eyes, their mode, their spot. */
    private void restore(@NotNull Seat seat) {
        if (seat.spectatedActorUniqueIdentifier != null) {
            viewerPort.watchThroughSelf(seat.viewer);
        }
        viewerPort.setGameMode(seat.viewer, seat.parkedGameMode);
        viewerPort.teleport(seat.viewer, seat.parkedLocation);
        seat.camera.destroy();
    }

    private void pointCameraAt(@NotNull Seat seat, @NotNull Location location) {
        seat.camera.setLocation(location);
        seat.camera.setFocusLocation(focusAhead(location));
    }

    private @NotNull Location poseLocation(@NotNull CameraPose pose) {
        return new Location(world, pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch());
    }

    /**
     * The point one block along the location's own facing: the focus the pose implies. The path
     * smoothed the rotation toward the real focus already, so deriving the focus back off the
     * facing keeps the camera object honest without re-deciding what is being watched.
     */
    private static @NotNull Location focusAhead(@NotNull Location location) {
        return location.clone().add(location.getDirection());
    }
}
