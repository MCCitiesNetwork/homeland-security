package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActorGuidance;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayTimelineImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Stage presence: an actor does not exist until its first recorded moment.
 * <p>
 * The timeline gives every actor an entrance keyframe a walk-in before its first attack, and this
 * is the visibility half of that - the actor is shown to nobody before that instant and to everybody
 * from it, in both playback directions. The failure this guards against is the quiet one: an actor
 * standing on stage from the first frame in a place the recording never put it, or - once presence
 * is tracked at all - a body that a rewind leaves behind, or a spawn packet re-sent to every viewer
 * on every one of the twenty ticks a second.
 * <p>
 * No server and no packets: the actors are recording fakes rather than {@code ReplayActorImp}, which
 * needs a live PacketEvents API. What is under test is which calls the replay makes and when.
 */
class ReplayStagePresenceTest {

    private static final long DURATION_MS = 10_000L;

    /** ALICE's track starts at zero: she is on stage before anything ticks. */
    private static final long ALICE_ENTRANCE_MS = 0L;

    /** BOB walks on partway through, which is what every test here is really about. */
    private static final long BOB_ENTRANCE_MS = 3_000L;

    private static final UUID VIEWER = Players.named("viewer");
    private static final UUID LATE_VIEWER = Players.named("late-viewer");

    /** Where BOB stands, and the chunk the recovery path is asked about. */
    private static final double BOB_X = 100.5D;
    private static final double BOB_Z = 100.5D;

    /** Built through the public positional constructor, with distinct in-bounds values. */
    private static final Supplier<ReplaySettings> CONFIG = () -> new ReplaySettings(
            2,      // tick-period-ticks
            1.0D,   // default-speed-multiplier
            0.25D,  // min-speed-multiplier
            8.0D,   // max-speed-multiplier
            1.5D,   // melee-attacker-offset-blocks
            4.3D,   // walk-pace-blocks-per-second
            20.0D,  // teleport-fallback-speed-blocks-per-second
            0.0D,   // lead-in-seconds: zero keeps the playhead arithmetic below undisplaced
            0.75D,  // pause-trim-margin-seconds
            true,   // play-fight-pauses: real-time pauses keep the playhead arithmetic below linear
            "<red>Victim", "<gold>Suspect", "<white>%name%", "<yellow>Next to attack",
            "<gray>No more actions",
            1.0D,   // marker-scale
            0.4D,   // marker-vertical-offset-blocks
            45.0D,  // projectile-speed-blocks-per-second
            200.0D, "end_rod", 0.5D, "smoke", // firearm speed, tracer particle, spacing, muzzle flash
            "current",
            5.0D    // viewer-teleport-offset-blocks
    );

    private static final Supplier<ReplayReconstructionSettings> RECONSTRUCTION = () -> new ReplayReconstructionSettings(
            0.03D,  // micro-jitter-blocks
            4.5D,   // entrance-distance-blocks
            60L,    // min-hold-slack-millis
            0.07D,  // activity-position-epsilon-blocks
            250L,   // authored-facing-window-millis
            800L    // weapon-draw-window-millis
    );

    @Test
    @DisplayName("an actor is shown to nobody before its entrance instant, and driven for nobody")
    void anActorDoesNotExistBeforeItsEntrance() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);

        Assertions.assertThat(stage.alice.spawnCount(VIEWER))
                .as("ALICE's track begins at zero, so she is on stage from the first frame")
                .isOne();
        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isZero();

        stage.replay.tick(2_000L);

        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isZero();
        Assertions.assertThat(stage.bob.applyCalls)
                .as("an actor nobody can see must cost nobody a packet")
                .isZero();
        Assertions.assertThat(stage.alice.applyCalls).isOne();
    }

    @Test
    @DisplayName("what rides an actor is mounted with its entrance and taken off before its exit")
    void whatRidesAnActorFollowsItsStagePresence() {
        // A marker rides its actor as a passenger, so it may only exist while the actor does. Shown
        // early it hangs in the air with nothing to ride; left behind on the way out it stays
        // floating where the body stood, because a passenger does not leave with its vehicle.
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);

        Assertions.assertThat(stage.replay.mountLog)
                .as("BOB has not walked on, so nothing of his is mounted anywhere yet")
                .noneMatch(entry -> entry.endsWith(Players.BOB.toString()));

        stage.replay.tick(BOB_ENTRANCE_MS + 500L);

        Assertions.assertThat(stage.replay.mountLog).containsExactly("mounted:" + Players.BOB);

        stage.replay.reverse();
        stage.replay.tick(2_000L);

        Assertions.assertThat(stage.replay.mountLog)
                .as("the label comes off, and only then does the body leave")
                .containsExactly("mounted:" + Players.BOB, "unmounted:" + Players.BOB);
        Assertions.assertThat(stage.bob.despawnCount(VIEWER)).isOne();
    }

    @Test
    @DisplayName("crossing the entrance forward walks the actor on, for every viewer, exactly once")
    void crossingTheEntranceForwardShowsTheActor() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);
        stage.replay.joinViewer(stage.lateViewer);

        stage.replay.tick(BOB_ENTRANCE_MS + 500L);

        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isOne();
        Assertions.assertThat(stage.bob.spawnCount(LATE_VIEWER)).isOne();
        Assertions.assertThat(stage.bob.applyCalls)
                .as("on stage from this frame on, so this frame already drives it")
                .isOne();

        // Twenty ticks a second for the rest of the fight: the actor is already standing there, and
        // a spawn per tick would be a respawn per tick on every client.
        stage.replay.tick(500L);
        stage.replay.tick(500L);
        stage.replay.tick(500L);

        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isOne();
        Assertions.assertThat(stage.bob.spawnCount(LATE_VIEWER)).isOne();
        Assertions.assertThat(stage.bob.despawnCount(VIEWER)).isZero();
    }

    @Test
    @DisplayName("rewinding back past the entrance takes the actor off stage again")
    void crossingTheEntranceBackwardHidesTheActor() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);
        stage.replay.tick(5_000L);
        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isOne();

        stage.replay.reverse();
        Assertions.assertThat(stage.replay.direction()).isEqualTo(PlaybackDirection.REVERSE);
        stage.replay.tick(2_500L); // playhead 2500, back before BOB's entrance

        Assertions.assertThat(stage.bob.despawnCount(VIEWER)).isOne();
        int applyCallsWhileOffStage = stage.bob.applyCalls;

        // And it stays off: further reverse frames send nothing, and nothing drives it.
        stage.replay.tick(500L);
        stage.replay.tick(500L);

        Assertions.assertThat(stage.bob.despawnCount(VIEWER)).isOne();
        Assertions.assertThat(stage.bob.applyCalls).isEqualTo(applyCallsWhileOffStage);
        Assertions.assertThat(stage.alice.despawnCount(VIEWER))
                .as("ALICE never left: her entrance is behind the playhead the whole way")
                .isZero();

        // Forward again over the same instant, and the actor walks back on.
        stage.replay.reverse();
        stage.replay.tick(2_000L);

        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isEqualTo(2);
    }

    @Test
    @DisplayName("a viewer joining mid-replay sees only the cast the playhead has introduced")
    void aJoiningViewerSeesOnlyTheActorsOnStage() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);
        stage.replay.tick(1_000L);

        stage.replay.joinViewer(stage.lateViewer);

        Assertions.assertThat(stage.alice.spawnCount(LATE_VIEWER)).isOne();
        Assertions.assertThat(stage.bob.spawnCount(LATE_VIEWER))
                .as("BOB has not walked on yet; joining must not be what introduces him")
                .isZero();

        // Past the entrance, a joiner gets the whole cast.
        stage.replay.tick(4_000L);
        Player thirdViewer = onlinePlayer(Players.CARL);
        stage.replay.joinViewer(thirdViewer);

        Assertions.assertThat(stage.alice.spawnCount(Players.CARL)).isOne();
        Assertions.assertThat(stage.bob.spawnCount(Players.CARL)).isOne();
    }

    @Test
    @DisplayName("leaving hides only what was shown, and hiding an absent actor sends nothing")
    void leavingHidesOnlyWhatWasShown() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);

        stage.replay.leaveViewer(stage.viewer);

        Assertions.assertThat(stage.alice.despawnCount(VIEWER)).isOne();
        Assertions.assertThat(stage.bob.despawnCount(VIEWER))
                .as("BOB was never shown to this viewer, so there is nothing to take back")
                .isZero();
    }

    @Test
    @DisplayName("a chunk load does not resurrect an actor whose entrance is still ahead")
    void chunkRecoveryRespectsTheEntrance() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);
        stage.replay.tick(1_000L);

        stage.replay.refreshActorsInChunk(stage.viewer, Players.OVERWORLD, chunkOf(BOB_X), chunkOf(BOB_Z));

        Assertions.assertThat(stage.bob.spawnCount(VIEWER))
                .as("the actor is not missing from the client's world - it is absent on purpose")
                .isZero();

        stage.replay.tick(4_000L);
        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isOne();

        stage.replay.refreshActorsInChunk(stage.viewer, Players.OVERWORLD, chunkOf(BOB_X), chunkOf(BOB_Z));

        Assertions.assertThat(stage.bob.spawnCount(VIEWER))
                .as("once on stage the recovery is exactly what it always was")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("restarting sends the late cast back off stage")
    void restartTakesTheCastBackOffStage() {
        Stage stage = new Stage();
        stage.replay.joinViewer(stage.viewer);
        stage.replay.tick(5_000L);
        Assertions.assertThat(stage.bob.spawnCount(VIEWER)).isOne();

        stage.replay.restart();

        Assertions.assertThat(stage.replay.playheadMs()).isZero();
        Assertions.assertThat(stage.bob.despawnCount(VIEWER))
                .as("the story starts over, so it starts over with nobody who had not walked on")
                .isOne();
        Assertions.assertThat(stage.alice.despawnCount(VIEWER)).isZero();
    }

    private static int chunkOf(double coordinate) {
        return ((int) Math.floor(coordinate)) >> 4;
    }

    /** A replay with two actors, one viewer already resolvable, and nothing else. */
    private static final class Stage {

        private final RecordingActor alice;
        private final RecordingActor bob;
        private final Player viewer;
        private final Player lateViewer;
        private final PresenceOnlyReplay replay;

        private Stage() {
            this.alice = new RecordingActor(Players.ALICE, track(Players.ALICE, ALICE_ENTRANCE_MS), 0.5D, 0.5D);
            this.bob = new RecordingActor(Players.BOB, track(Players.BOB, BOB_ENTRANCE_MS), BOB_X, BOB_Z);
            this.viewer = onlinePlayer(VIEWER);
            this.lateViewer = onlinePlayer(LATE_VIEWER);

            Map<UUID, ReplayActor> actorsByActorUniqueIdentifier = new LinkedHashMap<>();
            actorsByActorUniqueIdentifier.put(Players.ALICE, alice);
            actorsByActorUniqueIdentifier.put(Players.BOB, bob);
            ReplayTimeline timeline = new ReplayTimelineImp(DURATION_MS, Players.OVERWORLD,
                    List.of(alice.track(), bob.track()));

            this.replay = new PresenceOnlyReplay(timeline, actorsByActorUniqueIdentifier);
            this.replay.start();
        }
    }

    /**
     * A track that begins at its actor's entrance and holds until the end. Positions are distinct
     * per actor so the chunk recovery can be aimed at one of them.
     */
    private static ReplayActorTrack track(@NotNull UUID actorUniqueIdentifier, long entranceMs) {
        double x = Players.BOB.equals(actorUniqueIdentifier) ? BOB_X : 0.5D;
        double z = Players.BOB.equals(actorUniqueIdentifier) ? BOB_Z : 0.5D;
        return new ReplayActorTrackImp(actorUniqueIdentifier, List.of(
                keyframe(entranceMs, x - 4.5D, z, Set.of()),
                keyframe(entranceMs + 1_000L, x, z, Set.of(ReplayKeyframeEffect.SWING)),
                keyframe(DURATION_MS, x, z, Set.of())));
    }

    private static ReplayKeyframeImp keyframe(long timeMs, double x, double z, Set<ReplayKeyframeEffect> effects) {
        return new ReplayKeyframeImp(timeMs, x, 64.0D, z, 30.0f, 5.0f, new byte[] {11, 12}, false, effects);
    }

    /** A player the plugin's server answers with, and who is online when asked. */
    private static Player onlinePlayer(@NotNull UUID uniqueIdentifier) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(uniqueIdentifier);
        Mockito.when(player.isOnline()).thenReturn(true);
        PLAYERS.put(uniqueIdentifier, player);
        return player;
    }

    /** Everyone {@link #onlinePlayer(UUID)} has minted, for the shared server stub to resolve. */
    private static final Map<UUID, Player> PLAYERS = new LinkedHashMap<>();

    private static final HomelandSecurity PLUGIN = stubPlugin();

    private static HomelandSecurity stubPlugin() {
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getPlayer(ArgumentMatchers.any(UUID.class)))
                .thenAnswer(invocation -> PLAYERS.get(invocation.getArgument(0, UUID.class)));
        HomelandSecurity plugin = Plugins.mock();
        Mockito.when(plugin.getServer()).thenReturn(server);
        return plugin;
    }

    /**
     * The minimal concrete investigation replay: real presence and render mechanics, an investigation
     * that is asked nothing, and no corpse - the corpse choreography belongs to the murder subclass
     * and would only obscure what is under test here.
     */
    private static final class PresenceOnlyReplay extends InvestigationReplayImp<MurderInvestigation> {

        private static final NamespacedKey KEY = new NamespacedKey("homelandsecurity", "replay_stage_presence_test");

        /**
         * Every entrance and exit hook in the order it fired, as {@code "mounted:<actor>"} and
         * {@code "unmounted:<actor>"}. What rides an actor - a role label, mounted as a passenger -
         * is attached and detached through these, and the ordering against the despawn is the whole
         * point: a passenger does not leave with its vehicle.
         */
        private final List<String> mountLog = new ArrayList<>();

        private PresenceOnlyReplay(
                @NotNull ReplayTimeline timeline,
                @NotNull Map<UUID, ReplayActor> actorsByActorUniqueIdentifier
        ) {
            super(Mockito.mock(MurderInvestigation.class), timeline, actorsByActorUniqueIdentifier,
                    CONFIG, RECONSTRUCTION, PLUGIN, PLUGIN::cameraPathConfig, PLUGIN::packetEventsAPI, PLUGIN::replayCameraConfig);
        }

        @Override
        protected void onActorRefreshed(@NotNull ReplayActor actor, @NotNull Player viewer) {
            mountLog.add("mounted:" + actor.actorUniqueIdentifier());
        }

        @Override
        protected void onActorLeftStage(@NotNull ReplayActor actor, @NotNull Player viewer) {
            mountLog.add("unmounted:" + actor.actorUniqueIdentifier());
        }

        @Override
        public @NotNull NamespacedKey namespaceKey() {
            return KEY;
        }

        @Override
        public @NotNull Component description() {
            return Component.text("A replay with real presence mechanics and recording actors.");
        }

        @Override
        protected void onFrozenAtEnd() {
        }
    }

    /**
     * An actor with nothing behind it: it records who it was spawned for and how often, and sends no
     * packet anywhere. Deliberately not a {@code ReplayActorImp} - that one needs a live PacketEvents
     * API, and what is under test is which calls the replay makes rather than what they send.
     */
    private static final class RecordingActor implements ReplayActor {

        private static final NamespacedKey KEY = new NamespacedKey("homelandsecurity", "recording_actor");

        private final UUID actorUniqueIdentifier;
        private final UUID uniqueIdentifier = UUID.randomUUID();
        private final ReplayActorTrack track;
        private final Location currentLocation;

        /** Every spawn and despawn in order, duplicates included - a repeat is the defect. */
        private final List<UUID> spawns = new ArrayList<>();
        private final List<UUID> despawns = new ArrayList<>();
        private final Set<UUID> viewers = new LinkedHashSet<>();

        private int applyCalls;

        private RecordingActor(@NotNull UUID actorUniqueIdentifier, @NotNull ReplayActorTrack track, double x, double z) {
            this.actorUniqueIdentifier = actorUniqueIdentifier;
            this.track = track;
            // No world: the recovery path reads block coordinates off this and nothing else.
            this.currentLocation = new Location(null, x, 64.0D, z);
        }

        private int spawnCount(@NotNull UUID viewerUniqueIdentifier) {
            return (int) spawns.stream().filter(viewerUniqueIdentifier::equals).count();
        }

        private int despawnCount(@NotNull UUID viewerUniqueIdentifier) {
            return (int) despawns.stream().filter(viewerUniqueIdentifier::equals).count();
        }

        @Override
        public @NotNull UUID actorUniqueIdentifier() {
            return actorUniqueIdentifier;
        }

        @Override
        public @NotNull Location currentLocation() {
            return currentLocation;
        }

        @Override
        public @NotNull String displayNameText() {
            return Players.nameOf(actorUniqueIdentifier);
        }

        @Override
        public @NotNull ReplayActorTrack track() {
            return track;
        }

        @Override
        public void spawn(@NotNull Player viewer, @NotNull ReplayPose pose) {
            spawns.add(viewer.getUniqueId());
            viewers.add(viewer.getUniqueId());
        }

        @Override
        public void despawn(@NotNull Player viewer) {
            // Only a viewer who was being shown the actor counts, exactly as the real one's viewer
            // bookkeeping has it: hiding what was never shown is a no-op.
            if (viewers.remove(viewer.getUniqueId())) {
                despawns.add(viewer.getUniqueId());
            }
        }

        @Override
        public void apply(
                @NotNull Collection<Player> viewers,
                @NotNull ReplayPose pose,
                @NotNull ReplayActorGuidance guidance,
                boolean teleport,
                @NotNull PlaybackDirection playbackDirection
        ) {
            applyCalls++;
        }

        @Override
        public void playEffect(@NotNull Collection<Player> viewers, @NotNull ReplayKeyframeEffect effect) {
        }

        @Override
        public void playProjectileLaunch(
                @NotNull Collection<Player> viewers,
                @NotNull ReplayProjectileShot projectileShot
        ) {
        }

        @Override
        public void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing) {
        }

        /** The generic show, as the real actor has it: a spawn at where the actor stands now. */
        @Override
        public void showTo(@NotNull Player viewer) {
            spawn(viewer, track.poseAt(track.keyframes().getFirst().timeMs()));
        }

        @Override
        public void hideFrom(@NotNull Player viewer) {
            despawn(viewer);
        }

        @Override
        public @NotNull UUID uniqueIdentifier() {
            return uniqueIdentifier;
        }

        @Override
        public @NotNull Collection<UUID> viewers() {
            return List.copyOf(viewers);
        }

        @Override
        public void destroy() {
            viewers.clear();
        }

        @Override
        public @NotNull NamespacedKey namespaceKey() {
            return KEY;
        }

        @Override
        public @NotNull Component name() {
            return Component.text(Players.nameOf(actorUniqueIdentifier));
        }

        @Override
        public @NotNull Component description() {
            return Component.text("An actor that records what was asked of it.");
        }
    }
}
