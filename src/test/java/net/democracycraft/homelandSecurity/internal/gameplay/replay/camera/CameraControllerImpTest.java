package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentKeys;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraFrame;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPath;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPose;
import net.democracycraft.homelandSecurity.fixtures.Players;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayCameraConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * The controller's seat bookkeeping, against a fixture path and a recording port - no server, no
 * packets. What is under test is which effects the controller asks for and when: who is moved on a
 * tick, which pose applies, what a released seat gets back, and how a spectate ends. The port and
 * the actor directory are the seams the production {@code BukkitCameraViewerPort} and the replay
 * itself fill in; here they are scripted, exactly like the recording actors of the stage tests.
 */
class CameraControllerImpTest {

    private static final UUID VIEWER = Players.named("camera-viewer");
    private static final UUID SECOND_VIEWER = Players.named("camera-second-viewer");

    /**
     * Deliberately not SPECTATOR: the seat applies the <em>configured</em> mode, spectating forces
     * SPECTATOR regardless, and telling those two apart needs them to differ.
     */
    private static final Supplier<ReplayCameraConfig> CONFIG =
            () -> new ReplayCameraConfig("ADVENTURE", true);

    /** Where the viewer stood before the seat - distinct from every pose the path can produce. */
    private static final double PARKED_X = 7.25D;
    private static final double PARKED_Y = 64.0D;
    private static final double PARKED_Z = -3.75D;

    @Test
    @DisplayName("showTo parks the viewer's state and seats them at the ride's current pose")
    void showToParksTheViewerAndSeatsThemAtTheRidesCurrentPose() {
        Rig rig = new Rig();
        rig.playheadMs.set(5_000L);

        rig.controller.showTo(rig.viewer);

        assertThat(rig.port.gameModeChangesOf(VIEWER)).containsExactly(GameMode.ADVENTURE);
        assertThat(rig.port.teleportsOf(VIEWER)).hasSize(1);
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getFirst(), 5_000L);

        assertThat(rig.controller.getCamera(VIEWER)).isPresent();
        assertThat(rig.controller.getCamera(VIEWER).orElseThrow().getOwner()).isEqualTo(VIEWER);
        assertLocationMatchesPose(rig.controller.getCamera(VIEWER).orElseThrow().getLocation(), 5_000L);
        assertThat(rig.controller.getViewers()).containsExactly(VIEWER);
    }

    @Test
    @DisplayName("showing the same viewer twice is a no-op")
    void showingTheSameViewerTwiceIsANoOp() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);

        rig.controller.showTo(rig.viewer);

        assertThat(rig.port.teleportsOf(VIEWER))
                .as("a second show must not re-park state that is already the seat's own doing")
                .hasSize(1);
        assertThat(rig.port.gameModeChangesOf(VIEWER)).hasSize(1);
    }

    @Test
    @DisplayName("a tick carries every seated viewer along the path, and their cameras with them")
    void tickCarriesEverySeatedViewerAlongThePath() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);
        rig.controller.showTo(rig.secondViewer);

        rig.controller.tick(10_000L);

        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 10_000L);
        assertLocationMatchesPose(rig.port.teleportsOf(SECOND_VIEWER).getLast(), 10_000L);
        assertLocationMatchesPose(rig.controller.getCamera(VIEWER).orElseThrow().getLocation(), 10_000L);
        assertLocationMatchesPose(rig.controller.getCamera(SECOND_VIEWER).orElseThrow().getLocation(), 10_000L);
    }

    @Test
    @DisplayName("freecam stops the ride moving the viewer, but the camera keeps following them")
    void freecamStopsTheRideMovingTheViewerButTheCameraFollows() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);
        int teleportsWhileSeated = rig.port.teleportsOf(VIEWER).size();

        rig.controller.freecam(rig.viewer);
        assertThat(rig.controller.isFreecam(VIEWER)).isTrue();

        Location flown = new Location(rig.world, 500.5D, 91.25D, -321.75D, 12.5f, -8.0f);
        rig.port.placePlayerAt(VIEWER, flown);
        rig.controller.tick(8_000L);

        assertThat(rig.port.teleportsOf(VIEWER))
                .as("freecam is the player flying; the ride must not drag them back per tick")
                .hasSize(teleportsWhileSeated);
        Location cameraLocation = rig.controller.getCamera(VIEWER).orElseThrow().getLocation();
        assertThat(cameraLocation.getX()).isEqualTo(500.5D);
        assertThat(cameraLocation.getY()).isEqualTo(91.25D);
        assertThat(cameraLocation.getZ()).isEqualTo(-321.75D);
    }

    @Test
    @DisplayName("lockToPath snaps a freecam viewer back onto the ride at its current pose")
    void lockToPathSnapsBackToTheRidesCurrentPose() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);
        rig.controller.freecam(rig.viewer);
        rig.playheadMs.set(20_000L);

        rig.controller.lockToPath(rig.viewer);

        assertThat(rig.controller.isFreecam(VIEWER)).isFalse();
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 20_000L);

        rig.controller.tick(21_000L);
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 21_000L);
    }

    @Test
    @DisplayName("spectate locks the client camera to the actor and leaves the body to the seat")
    void spectatePutsTheClientBehindTheActorsEyes() {
        Rig rig = new Rig();
        rig.directory.addActor(Players.ALICE, 777, new Location(rig.world, 33.5D, 65.0D, -18.5D));
        rig.controller.showTo(rig.viewer);
        int teleportsWhileSeated = rig.port.teleportsOf(VIEWER).size();

        rig.controller.spectate(rig.viewer, Players.ALICE);

        assertThat(rig.port.cameraTargetsOf(VIEWER)).containsExactly("entity:777");
        assertThat(rig.port.gameModeChangesOf(VIEWER).getLast())
                .as("the client only follows a camera entity in spectator mode")
                .isEqualTo(GameMode.SPECTATOR);
        assertThat(rig.controller.getSpectatedActor(VIEWER)).contains(Players.ALICE);

        rig.controller.tick(9_000L);

        assertThat(rig.port.teleportsOf(VIEWER))
                .as("the client camera rides the actor; moving the body would fight it")
                .hasSize(teleportsWhileSeated);
        Location cameraLocation = rig.controller.getCamera(VIEWER).orElseThrow().getLocation();
        assertThat(cameraLocation.getX())
                .as("the camera bookkeeping stays honest with where the actor stands")
                .isEqualTo(33.5D);
    }

    @Test
    @DisplayName("a spectate ends by itself when the actor leaves the stage")
    void spectateEndsItselfWhenTheActorLeavesTheStage() {
        Rig rig = new Rig();
        rig.directory.addActor(Players.ALICE, 777, new Location(rig.world, 33.5D, 65.0D, -18.5D));
        rig.controller.showTo(rig.viewer);
        rig.controller.spectate(rig.viewer, Players.ALICE);

        rig.directory.takeOffStage(Players.ALICE);
        rig.controller.tick(11_000L);

        assertThat(rig.port.cameraTargetsOf(VIEWER)).containsExactly("entity:777", "self");
        assertThat(rig.port.gameModeChangesOf(VIEWER).getLast())
                .as("out of the forced spectator mode, back into the seat's configured one")
                .isEqualTo(GameMode.ADVENTURE);
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 11_000L);
        assertThat(rig.port.spectateEndNoticesOf(VIEWER)).isEqualTo(1);
        assertThat(rig.controller.getSpectatedActor(VIEWER)).isEmpty();

        rig.controller.tick(12_000L);
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 12_000L);
    }

    @Test
    @DisplayName("spectate refuses an actor without a body, and one that is off stage")
    void spectateRefusesAnUnwatchableActor() {
        Rig rig = new Rig();
        rig.directory.addBodilessActor(Players.BOB);
        rig.directory.addActor(Players.CARL, 888, new Location(rig.world, 40.5D, 66.0D, -20.5D));
        rig.directory.takeOffStage(Players.CARL);
        rig.controller.showTo(rig.viewer);

        rig.controller.spectate(rig.viewer, Players.BOB);
        rig.controller.spectate(rig.viewer, Players.CARL);

        assertThat(rig.port.cameraTargetsOf(VIEWER))
                .as("no camera packet may name a body the viewer's client does not have")
                .isEmpty();
        assertThat(rig.controller.getSpectatedActor(VIEWER)).isEmpty();
    }

    @Test
    @DisplayName("spectating a null actor returns the viewer to the ride")
    void spectateWithNullReturnsToTheRide() {
        Rig rig = new Rig();
        rig.directory.addActor(Players.ALICE, 777, new Location(rig.world, 33.5D, 65.0D, -18.5D));
        rig.controller.showTo(rig.viewer);
        rig.controller.spectate(rig.viewer, Players.ALICE);
        rig.playheadMs.set(15_000L);

        rig.controller.spectate(rig.viewer, null);

        assertThat(rig.port.cameraTargetsOf(VIEWER)).containsExactly("entity:777", "self");
        assertThat(rig.controller.getSpectatedActor(VIEWER)).isEmpty();
        assertLocationMatchesPose(rig.port.teleportsOf(VIEWER).getLast(), 15_000L);
    }

    @Test
    @DisplayName("hideFrom restores exactly what the seat parked, and forgets the seat")
    void hideFromRestoresTheParkedStateAndForgetsTheSeat() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);

        rig.controller.hideFrom(rig.viewer);

        assertThat(rig.port.gameModeChangesOf(VIEWER).getLast()).isEqualTo(GameMode.SURVIVAL);
        Location restored = rig.port.teleportsOf(VIEWER).getLast();
        assertThat(restored.getX()).isEqualTo(PARKED_X);
        assertThat(restored.getY()).isEqualTo(PARKED_Y);
        assertThat(restored.getZ()).isEqualTo(PARKED_Z);
        assertThat(rig.controller.getCamera(VIEWER)).isEmpty();
        assertThat(rig.controller.getViewers()).isEmpty();

        int teleportsAfterRestore = rig.port.teleportsOf(VIEWER).size();
        rig.controller.hideFrom(rig.viewer);
        assertThat(rig.port.teleportsOf(VIEWER))
                .as("hiding from a non-viewer is a no-op, per the stage-component contract")
                .hasSize(teleportsAfterRestore);
    }

    @Test
    @DisplayName("hiding a spectating viewer hands the client camera back before restoring them")
    void hideFromASpectatingViewerHandsTheClientCameraBack() {
        Rig rig = new Rig();
        rig.directory.addActor(Players.ALICE, 777, new Location(rig.world, 33.5D, 65.0D, -18.5D));
        rig.controller.showTo(rig.viewer);
        rig.controller.spectate(rig.viewer, Players.ALICE);

        rig.controller.hideFrom(rig.viewer);

        assertThat(rig.port.cameraTargetsOf(VIEWER))
                .as("a client left staring through a despawning NPC has no camera at all")
                .containsExactly("entity:777", "self");
        assertThat(rig.port.gameModeChangesOf(VIEWER).getLast()).isEqualTo(GameMode.SURVIVAL);
    }

    @Test
    @DisplayName("destroy restores every online seat and skips the offline ones")
    void destroyRestoresEverySeat() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);
        rig.controller.showTo(rig.secondViewer);
        when(rig.secondViewer.isOnline()).thenReturn(false);
        int offlineTeleports = rig.port.teleportsOf(SECOND_VIEWER).size();

        rig.controller.destroy();

        assertThat(rig.port.gameModeChangesOf(VIEWER).getLast()).isEqualTo(GameMode.SURVIVAL);
        assertThat(rig.port.teleportsOf(SECOND_VIEWER))
                .as("there is no client to restore; the session row owns their way back")
                .hasSize(offlineTeleports);
        assertThat(rig.controller.getViewers()).isEmpty();
    }

    @Test
    @DisplayName("dropSeat forgets a disconnected viewer without touching them")
    void dropSeatForgetsWithoutTouchingThePlayer() {
        Rig rig = new Rig();
        rig.controller.showTo(rig.viewer);
        int teleports = rig.port.teleportsOf(VIEWER).size();
        int gameModeChanges = rig.port.gameModeChangesOf(VIEWER).size();

        rig.controller.dropSeat(VIEWER);

        assertThat(rig.controller.getCamera(VIEWER)).isEmpty();
        assertThat(rig.port.teleportsOf(VIEWER)).hasSize(teleports);
        assertThat(rig.port.gameModeChangesOf(VIEWER)).hasSize(gameModeChanges);
    }

    // ---------------------------------------------------------------- the rig and its fakes

    /** The fixture pose is injective in time, so asserting a location names one playhead only. */
    private static void assertLocationMatchesPose(@NotNull Location location, long playheadMs) {
        assertThat(location.getX()).isEqualTo(FixturePath.poseX(playheadMs));
        assertThat(location.getY()).isEqualTo(FixturePath.poseY(playheadMs));
        assertThat(location.getZ()).isEqualTo(FixturePath.poseZ(playheadMs));
    }

    /** A controller over one fixture path, one recording port and two mock viewers. */
    private static final class Rig {

        private final World world = mock(World.class);
        private final Player viewer = onlinePlayer(VIEWER);
        private final Player secondViewer = onlinePlayer(SECOND_VIEWER);
        private final RecordingPort port = new RecordingPort(world);
        private final FixtureDirectory directory = new FixtureDirectory();
        private final AtomicLong playheadMs = new AtomicLong();
        private final CameraControllerImp controller;

        private Rig() {
            port.placePlayerAt(VIEWER, new Location(world, PARKED_X, PARKED_Y, PARKED_Z, 90.0f, 5.0f));
            port.placePlayerAt(SECOND_VIEWER, new Location(world, PARKED_X + 2.0D, PARKED_Y, PARKED_Z, 90.0f, 5.0f));
            controller = new CameraControllerImp(
                    new FixturePath(), world, CONFIG, port, directory, playheadMs::get);
        }

        private static Player onlinePlayer(@NotNull UUID uniqueIdentifier) {
            Player player = mock(Player.class);
            when(player.getUniqueId()).thenReturn(uniqueIdentifier);
            when(player.isOnline()).thenReturn(true);
            return player;
        }
    }

    /**
     * A ride whose pose is a pure function of time, distinct on every axis, so any location the
     * controller produces can be traced back to exactly one playhead instant.
     */
    private static final class FixturePath implements CameraPath {

        private static final long DURATION_MS = 60_000L;

        static double poseX(long timeMs) {
            return 1.5D + timeMs * 0.01D;
        }

        static double poseY(long timeMs) {
            return 70.25D + timeMs * 0.001D;
        }

        static double poseZ(long timeMs) {
            return -2.75D - timeMs * 0.01D;
        }

        @Override
        public @NotNull List<CameraFrame> getFrames() {
            return List.of(new FixtureFrame(0L), new FixtureFrame(DURATION_MS));
        }

        @Override
        public @NotNull CameraPose poseAt(long playheadMs) {
            long clamped = Math.clamp(playheadMs, 0L, DURATION_MS);
            return new FixturePose(poseX(clamped), poseY(clamped), poseZ(clamped),
                    (float) (clamped % 360L), 12.5f);
        }

        @Override
        public long getDurationMs() {
            return DURATION_MS;
        }

        @Override
        public @NotNull NamespacedKey getNamespaceKey() {
            return ReplayComponentKeys.CAMERA_PATH;
        }

        @Override
        public @NotNull Component getName() {
            return ReplayComponentKeys.CAMERA_PATH_NAME;
        }

        @Override
        public @NotNull Component getDescription() {
            return ReplayComponentKeys.CAMERA_PATH_DESCRIPTION;
        }
    }

    private record FixturePose(double x, double y, double z, float yaw, float pitch) implements CameraPose {

        @Override
        public double getX() {
            return x;
        }

        @Override
        public double getY() {
            return y;
        }

        @Override
        public double getZ() {
            return z;
        }

        @Override
        public float getYaw() {
            return yaw;
        }

        @Override
        public float getPitch() {
            return pitch;
        }
    }

    /** The two frames the fixture path admits to, so {@code getFrames} honors "never empty". */
    private record FixtureFrame(long timeMs) implements CameraFrame {

        @Override
        public @NotNull Location getLocation() {
            return new Location(null, FixturePath.poseX(timeMs), FixturePath.poseY(timeMs), FixturePath.poseZ(timeMs));
        }

        @Override
        public long getTimeMs() {
            return timeMs;
        }

        @Override
        public @NotNull Location getFocusLocation() {
            return new Location(null, FixturePath.poseX(timeMs) + 1.0D, FixturePath.poseY(timeMs),
                    FixturePath.poseZ(timeMs));
        }

        @Override
        public @NotNull NamespacedKey getNamespaceKey() {
            return ReplayComponentKeys.CAMERA_FRAME;
        }

        @Override
        public @NotNull Component getName() {
            return Component.text("Fixture frame");
        }

        @Override
        public @NotNull Component getDescription() {
            return Component.text("A frame of the fixture ride at " + timeMs + "ms.");
        }
    }

    /**
     * Records every effect the controller asks for, per viewer, and answers position reads from a
     * scripted map - a teleport moves the scripted position too, the way the real server would.
     */
    private static final class RecordingPort implements CameraViewerPort {

        private final World world;
        private final Map<UUID, Location> positions = new HashMap<>();
        private final Map<UUID, List<Location>> teleports = new LinkedHashMap<>();
        private final Map<UUID, List<GameMode>> gameModeChanges = new LinkedHashMap<>();
        private final Map<UUID, List<String>> cameraTargets = new LinkedHashMap<>();
        private final Map<UUID, Integer> spectateEndNotices = new HashMap<>();

        private RecordingPort(@NotNull World world) {
            this.world = world;
        }

        void placePlayerAt(@NotNull UUID viewerUniqueIdentifier, @NotNull Location location) {
            positions.put(viewerUniqueIdentifier, location.clone());
        }

        @NotNull List<Location> teleportsOf(@NotNull UUID viewerUniqueIdentifier) {
            return teleports.getOrDefault(viewerUniqueIdentifier, List.of());
        }

        @NotNull List<GameMode> gameModeChangesOf(@NotNull UUID viewerUniqueIdentifier) {
            return gameModeChanges.getOrDefault(viewerUniqueIdentifier, List.of());
        }

        @NotNull List<String> cameraTargetsOf(@NotNull UUID viewerUniqueIdentifier) {
            return cameraTargets.getOrDefault(viewerUniqueIdentifier, List.of());
        }

        int spectateEndNoticesOf(@NotNull UUID viewerUniqueIdentifier) {
            return spectateEndNotices.getOrDefault(viewerUniqueIdentifier, 0);
        }

        @Override
        public @NotNull Location locationOf(@NotNull Player viewer) {
            Location position = positions.get(viewer.getUniqueId());
            return position != null ? position.clone() : new Location(world, 0.0D, 0.0D, 0.0D);
        }

        @Override
        public @NotNull GameMode gameModeOf(@NotNull Player viewer) {
            List<GameMode> changes = gameModeChangesOf(viewer.getUniqueId());
            return changes.isEmpty() ? GameMode.SURVIVAL : changes.getLast();
        }

        @Override
        public void setGameMode(@NotNull Player viewer, @NotNull GameMode gameMode) {
            gameModeChanges.computeIfAbsent(viewer.getUniqueId(), _ -> new ArrayList<>()).add(gameMode);
        }

        @Override
        public void teleport(@NotNull Player viewer, @NotNull Location destination) {
            teleports.computeIfAbsent(viewer.getUniqueId(), _ -> new ArrayList<>()).add(destination.clone());
            positions.put(viewer.getUniqueId(), destination.clone());
        }

        @Override
        public void watchThroughEntity(@NotNull Player viewer, int entityId) {
            cameraTargets.computeIfAbsent(viewer.getUniqueId(), _ -> new ArrayList<>()).add("entity:" + entityId);
        }

        @Override
        public void watchThroughSelf(@NotNull Player viewer) {
            cameraTargets.computeIfAbsent(viewer.getUniqueId(), _ -> new ArrayList<>()).add("self");
        }

        @Override
        public void notifySpectateEnded(@NotNull Player viewer) {
            spectateEndNotices.merge(viewer.getUniqueId(), 1, Integer::sum);
        }
    }

    /** A cast the test scripts: who has a body, who stands on stage, and where. */
    private static final class FixtureDirectory implements CameraActorDirectory {

        private final Map<UUID, Integer> entityIds = new HashMap<>();
        private final Map<UUID, Location> locations = new HashMap<>();
        private final Set<UUID> onStage = new HashSet<>();

        void addActor(@NotNull UUID actorUniqueIdentifier, int entityId, @NotNull Location location) {
            entityIds.put(actorUniqueIdentifier, entityId);
            locations.put(actorUniqueIdentifier, location.clone());
            onStage.add(actorUniqueIdentifier);
        }

        void addBodilessActor(@NotNull UUID actorUniqueIdentifier) {
            onStage.add(actorUniqueIdentifier);
        }

        void takeOffStage(@NotNull UUID actorUniqueIdentifier) {
            onStage.remove(actorUniqueIdentifier);
        }

        @Override
        public @NotNull OptionalInt entityIdOf(@NotNull UUID actorUniqueIdentifier) {
            Integer entityId = entityIds.get(actorUniqueIdentifier);
            return entityId != null ? OptionalInt.of(entityId) : OptionalInt.empty();
        }

        @Override
        public boolean isOnStage(@NotNull UUID actorUniqueIdentifier) {
            return onStage.contains(actorUniqueIdentifier);
        }

        @Override
        public @Nullable Location locationOf(@NotNull UUID actorUniqueIdentifier) {
            Location location = locations.get(actorUniqueIdentifier);
            return location != null ? location.clone() : null;
        }
    }
}
