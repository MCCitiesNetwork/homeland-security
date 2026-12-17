package com.minecraftcitiesnetwork.homelandsecurity.replay;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.InvestigationReplay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.Replay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimelineFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import com.minecraftcitiesnetwork.homelandsecurity.replay.actor.ReplayActorImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PlayerSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.Skins;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Owns every running replay and every viewer session.
 * <p>
 * The session row is the one piece of persistent state, and its lifecycle is the contract: saved
 * <em>before</em> the viewer is moved, deleted only <em>after</em> they are restored. Every exit
 * path - the command, a disconnection, a shutdown - funnels into the same restore, so a viewer
 * can never be stranded inside a replay with the server having forgotten where they came from.
 * <p>
 * One scheduler drives every replay: started lazily with the first, cancelled with the last, each
 * run measuring real elapsed time so playback speed survives server lag honestly.
 */
public class ReplayManagerImp implements ReplayManager {

    private static final @NotNull String LOG_PREFIX = "Replays";

    private static final @NotNull String FALLBACK_ACTOR_NAME = "Unknown";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<ProfileService> profileService;
    private final @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI;
    private final @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfig;
    private final @NotNull Supplier<PathfindingService> pathfindingService;
    private final @NotNull Supplier<ReplayReconstructionSettings> replayReconstructionConfig;
    private final @NotNull Supplier<CameraPathSettings> cameraPathConfig;
    private final @NotNull Supplier<ReplayCameraSettings> replayCameraConfig;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplaySettings> replayConfig;

    private final @NotNull ReplaySessionsModule sessionsModule;

    private final @NotNull ReplayTimelineFactory<MurderInvestigation> murderTimelineFactory;

    private final @NotNull Map<UUID, InvestigationReplayImp<?>> replaysByInvestigation = new ConcurrentHashMap<>();

    private final @NotNull Map<UUID, InvestigationReplayImp<?>> replaysByViewer = new ConcurrentHashMap<>();

    private final @NotNull Map<UUID, ReplayViewerSession> sessionsByViewer = new ConcurrentHashMap<>();

    /** Same shape as the clue and NPC registries: one replay under every type it is assignable to. */
    private final @NotNull Map<Class<? extends Replay>, List<Replay>> replaysByType = new ConcurrentHashMap<>();

    /** Builds in flight, so two detectives starting the same case share one build instead of racing. */
    private final @NotNull Map<UUID, CompletableFuture<MurderInvestigationReplayImp>> pendingBuilds = new ConcurrentHashMap<>();

    private @Nullable BukkitTask tickTask;

    private long lastTickNanos;

    public ReplayManagerImp(
            @NotNull Plugin plugin,
            @NotNull Logger logger,
            @NotNull Supplier<ProfileService> profileService,
            @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI,
            @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfig,
            @NotNull Supplier<PathfindingService> pathfindingService,
            @NotNull Supplier<ReplayReconstructionSettings> replayReconstructionConfig,
            @NotNull Supplier<CameraPathSettings> cameraPathConfig,
            @NotNull Supplier<ReplayCameraSettings> replayCameraConfig,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager,
            @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull ReplaySessionsModule sessionsModule,
            @NotNull ReplayTimelineFactory<MurderInvestigation> murderTimelineFactory
    ) {
        this.plugin = plugin;
        this.logger = logger;
        this.profileService = profileService;
        this.packetEventsAPI = packetEventsAPI;
        this.replayActorPhysicsConfig = replayActorPhysicsConfig;
        this.pathfindingService = pathfindingService;
        this.replayReconstructionConfig = replayReconstructionConfig;
        this.cameraPathConfig = cameraPathConfig;
        this.replayCameraConfig = replayCameraConfig;
        this.crimeSceneManager = crimeSceneManager;
        this.replayConfig = replayConfig;
        this.sessionsModule = sessionsModule;
        this.murderTimelineFactory = murderTimelineFactory;
    }

    @Override
    public @NotNull CompletableFuture<? extends InvestigationReplay<?>> startOrJoin(
            @NotNull Investigation<?, ?> investigation,
            @NotNull Player viewer
    ) {
        // The gate every way in passes through. The command and the case screen hide what this
        // refuses, but a typed reference or a stale button can still arrive for a case they did not
        // show - and joining somebody else's running replay is watching it just the same.
        if (!ReplayAccess.mayWatch(viewer, investigation)) {
            Messages.send(viewer, MessageKeys.REPLAY_NOT_ALLOWED);
            return CompletableFuture.failedFuture(
                    new IllegalStateException("The viewer may not watch this case's replay."));
        }

        UUID viewerUniqueIdentifier = viewer.getUniqueId();
        UUID investigationUniqueIdentifier = investigation.uniqueIdentifier();

        InvestigationReplayImp<?> currentReplay = replaysByViewer.get(viewerUniqueIdentifier);
        if (currentReplay != null) {
            if (currentReplay.investigation().uniqueIdentifier().equals(investigationUniqueIdentifier)) {
                return CompletableFuture.completedFuture(currentReplay);
            }
            Messages.send(viewer, MessageKeys.REPLAY_ALREADY_VIEWING);
            return CompletableFuture.failedFuture(
                    new IllegalStateException("The viewer is already inside a different replay."));
        }

        InvestigationReplayImp<?> runningReplay = replaysByInvestigation.get(investigationUniqueIdentifier);
        if (runningReplay instanceof MurderInvestigationReplayImp murderReplay) {
            return joinReplay(murderReplay, viewer, MessageKeys.REPLAY_JOINED);
        }

        if (!(investigation instanceof MurderInvestigation murderInvestigation)) {
            Messages.send(viewer, MessageKeys.REPLAY_UNSUPPORTED_TYPE);
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("This investigation type has no replay."));
        }

        Messages.send(viewer, MessageKeys.REPLAY_PREPARING,
                Messages.value("reference", CaseReference.label(investigationUniqueIdentifier)));

        // compute, not computeIfAbsent: a done future is stale by definition - its replay either
        // registered itself (caught by the running-replay check above) or failed - so it is
        // replaced rather than joined, and the best-effort cleanup below can never strand one.
        CompletableFuture<MurderInvestigationReplayImp> pendingBuild = pendingBuilds.compute(
                investigationUniqueIdentifier, (_, existingBuild) ->
                        existingBuild != null && !existingBuild.isDone()
                                ? existingBuild
                                : buildReplay(murderInvestigation));

        CompletableFuture<MurderInvestigationReplayImp> result = new CompletableFuture<>();
        pendingBuild.whenComplete((replay, buildFailure) -> runOnMainThread(() -> {
            if (buildFailure != null) {
                reportBuildFailure(viewer, buildFailure);
                result.completeExceptionally(buildFailure);
                return;
            }
            if (!viewer.isOnline()) {
                destroyIfAbandoned(replay);
                result.completeExceptionally(new IllegalStateException("The viewer went offline while preparing."));
                return;
            }
            InvestigationReplayImp<?> replayMeanwhile = replaysByViewer.get(viewerUniqueIdentifier);
            if (replayMeanwhile != null) {
                if (replayMeanwhile == replay) {
                    result.complete(replay);
                } else {
                    Messages.send(viewer, MessageKeys.REPLAY_ALREADY_VIEWING);
                    result.completeExceptionally(
                            new IllegalStateException("The viewer entered another replay while preparing."));
                }
                return;
            }
            joinReplay(replay, viewer, MessageKeys.REPLAY_STARTED).whenComplete((joined, joinFailure) -> {
                if (joinFailure != null) {
                    result.completeExceptionally(joinFailure);
                } else {
                    result.complete(joined);
                }
            });
        }));
        return result;
    }

    /**
     * Builds the whole replay off the main thread - timeline first, then every actor's snapshot -
     * and constructs the world-facing objects back on it.
     */
    private @NotNull CompletableFuture<MurderInvestigationReplayImp> buildReplay(
            @NotNull MurderInvestigation murderInvestigation
    ) {
        CompletableFuture<MurderInvestigationReplayImp> build = murderTimelineFactory
                .createTimeline(murderInvestigation)
                .thenCompose(timeline -> resolveActorSnapshots(timeline)
                        .thenCompose(snapshots -> constructReplay(murderInvestigation, timeline, snapshots)));

        build.whenComplete((_, _) ->
                pendingBuilds.remove(murderInvestigation.uniqueIdentifier(), build));
        return build;
    }

    /**
     * Resolves the snapshot behind every track's actor: a live extraction for online players, a
     * profile-service lookup for everyone else - the same path that skins a corpse. Lookups that
     * fail degrade to the default skin rather than fail the replay.
     */
    private @NotNull CompletableFuture<Map<UUID, PlayerSnapshot>> resolveActorSnapshots(@NotNull ReplayTimeline timeline) {
        CompletableFuture<Map<UUID, PlayerSnapshot>> resolved = new CompletableFuture<>();
        runOnMainThread(() -> {
            World world = plugin.getServer().getWorld(timeline.worldUniqueIdentifier());
            if (world == null) {
                resolved.completeExceptionally(new IllegalStateException("The replay's world is not loaded."));
                return;
            }

            Map<UUID, PlayerSnapshot> snapshots = new ConcurrentHashMap<>();
            List<CompletableFuture<Void>> lookups = new ArrayList<>();
            for (ReplayActorTrack track : timeline.tracks()) {
                UUID actorUniqueIdentifier = track.actorUniqueIdentifier();
                ReplayPose openingPose = track.poseAt(0);
                Location openingLocation = new Location(world,
                        openingPose.x(), openingPose.y(), openingPose.z(),
                        openingPose.yaw(), openingPose.pitch());

                Player onlineActor = plugin.getServer().getPlayer(actorUniqueIdentifier);
                if (onlineActor != null && onlineActor.isOnline()) {
                    PlayerSnapshot liveSnapshot = PlayerSnapshot.extractFromPlayer(onlineActor, false);
                    snapshots.put(actorUniqueIdentifier,
                            new PlayerSnapshot(liveSnapshot.profile(), openingLocation, Map.of()));
                } else {
                    lookups.add(resolveOfflineSnapshot(actorUniqueIdentifier, openingLocation)
                            .thenAccept(snapshot -> snapshots.put(actorUniqueIdentifier, snapshot)));
                }
            }

            CompletableFuture.allOf(lookups.toArray(CompletableFuture[]::new))
                    .whenComplete((_, lookupFailure) -> {
                        if (lookupFailure != null) {
                            resolved.completeExceptionally(lookupFailure);
                        } else {
                            resolved.complete(snapshots);
                        }
                    });
        });
        return resolved;
    }

    private @NotNull CompletableFuture<PlayerSnapshot> resolveOfflineSnapshot(
            @NotNull UUID actorUniqueIdentifier,
            @NotNull Location openingLocation
    ) {
        var skinLookup = profileService.get().getSkin(actorUniqueIdentifier)
                .exceptionally(_ -> Optional.empty());
        var nameLookup = profileService.get().getName(actorUniqueIdentifier)
                .exceptionally(_ -> Optional.empty());

        return skinLookup.thenCombine(nameLookup, (skin, name) -> {
            String actorName = name.filter(known -> !known.isBlank()).orElse(FALLBACK_ACTOR_NAME);
            UserProfile profile = skin
                    .map(worn -> new UserProfile(actorUniqueIdentifier, actorName, List.of(Skins.toTextureProperty(worn))))
                    .orElseGet(() -> new UserProfile(actorUniqueIdentifier, actorName));
            return new PlayerSnapshot(profile, openingLocation, Map.of());
        });
    }

    /** Constructs actors and replay on the main thread, registers it and sets it playing. */
    private @NotNull CompletableFuture<MurderInvestigationReplayImp> constructReplay(
            @NotNull MurderInvestigation murderInvestigation,
            @NotNull ReplayTimeline timeline,
            @NotNull Map<UUID, PlayerSnapshot> snapshots
    ) {
        CompletableFuture<MurderInvestigationReplayImp> constructed = new CompletableFuture<>();
        runOnMainThread(() -> {
            try {
                Map<UUID, ReplayActor> actors = new LinkedHashMap<>();
                for (ReplayActorTrack track : timeline.tracks()) {
                    PlayerSnapshot snapshot = snapshots.get(track.actorUniqueIdentifier());
                    if (snapshot == null) {
                        continue;
                    }
                    actors.put(track.actorUniqueIdentifier(), new ReplayActorImp(snapshot, track, plugin, packetEventsAPI,
                            replayConfig, replayActorPhysicsConfig, pathfindingService));
                }

                MurderInvestigationReplayImp replay = new MurderInvestigationReplayImp(
                        murderInvestigation, timeline, actors, replayConfig,
                        // Supplier, not value: /hs reload swaps the instance, and a replay outlives
                        // a reload - it must render the frame after one by the new settings.
                        replayReconstructionConfig, plugin, cameraPathConfig, packetEventsAPI, replayCameraConfig, crimeSceneManager);
                replay.setSpeedMultiplier(replayConfig.get().defaultSpeedMultiplier());

                replaysByInvestigation.put(murderInvestigation.uniqueIdentifier(), replay);
                indexByType(replay);
                ensureTickerRunning();
                // Deliberately NOT started here: the session save and main-thread hops between
                // construction and the join take real time, and a replay playing to an empty room
                // burns its opening - a short one could even freeze FINISHED before anyone saw a
                // frame. The first join starts it.

                constructed.complete(replay);
            } catch (RuntimeException constructionFailure) {
                constructed.completeExceptionally(constructionFailure);
            }
        });
        return constructed;
    }

    /**
     * The join sequence, in its contractual order: capture, persist the session and wait for it,
     * gamemode, teleport, render, and only then the viewer set.
     */
    private @NotNull CompletableFuture<MurderInvestigationReplayImp> joinReplay(
            @NotNull MurderInvestigationReplayImp replay,
            @NotNull Player viewer,
            @NotNull String joinedMessageKey
    ) {
        UUID viewerUniqueIdentifier = viewer.getUniqueId();
        UUID investigationUniqueIdentifier = replay.investigation().uniqueIdentifier();
        Location originalLocation = Positions.of(viewer).clone();
        GameMode originalGameMode = viewer.getGameMode();
        long startedAtEpochMs = System.currentTimeMillis();

        ReplaySessionEntity sessionRow = ReplaySessionsModule.buildSessionEntry(
                viewerUniqueIdentifier, investigationUniqueIdentifier,
                originalLocation, originalGameMode, startedAtEpochMs);

        CompletableFuture<MurderInvestigationReplayImp> joined = new CompletableFuture<>();
        sessionsModule.saveSession(sessionRow).whenComplete((_, saveFailure) -> runOnMainThread(() -> {
            if (saveFailure != null) {
                StyledLog.error(logger, LOG_PREFIX,
                        "Could not persist a replay session, the viewer stays out", saveFailure);
                Messages.send(viewer, MessageKeys.REPLAY_FAILED);
                joined.completeExceptionally(saveFailure);
                return;
            }
            if (!viewer.isOnline()) {
                sessionsModule.deleteByViewer(viewerUniqueIdentifier);
                destroyIfAbandoned(replay);
                joined.completeExceptionally(new IllegalStateException("The viewer went offline while joining."));
                return;
            }
            if (replay.state() == ReplayState.STOPPED) {
                sessionsModule.deleteByViewer(viewerUniqueIdentifier);
                Messages.send(viewer, MessageKeys.REPLAY_FAILED);
                joined.completeExceptionally(new IllegalStateException("The replay stopped while joining."));
                return;
            }

            sessionsByViewer.put(viewerUniqueIdentifier, new ReplayViewerSession(
                    viewerUniqueIdentifier, investigationUniqueIdentifier,
                    originalLocation, originalGameMode, startedAtEpochMs));
            replaysByViewer.put(viewerUniqueIdentifier, replay);

            replayConfig.get().gameModeDuringReplay().ifPresent(viewer::setGameMode);

            startVantage(replay).ifPresent(vantage -> PluginTeleport.perform(viewer, vantage));

            replay.joinViewer(viewer);
            // Idempotent: only a PREPARING replay starts, so the first viewer sets it playing and
            // every later joiner lands mid-flight without touching the state.
            replay.start();

            Messages.send(viewer, joinedMessageKey,
                    Messages.value("reference", CaseReference.label(investigationUniqueIdentifier)));
            joined.complete(replay);
        }));
        return joined;
    }

    /**
     * Where a joining viewer lands: the victim track's opening position, stepped back along its
     * yaw so the viewer sees the opening instead of standing inside it.
     */
    private @NotNull Optional<Location> startVantage(@NotNull MurderInvestigationReplayImp replay) {
        World world = plugin.getServer().getWorld(replay.timeline().worldUniqueIdentifier());
        if (world == null) {
            return Optional.empty();
        }

        ReplayActorTrack victimTrack = replay.victimTrack();
        List<ReplayKeyframe> keyframes = victimTrack.keyframes();
        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        if (keyframes.isEmpty()) {
            ReplayPose openingPose = victimTrack.poseAt(0);
            x = openingPose.x();
            y = openingPose.y();
            z = openingPose.z();
            yaw = openingPose.yaw();
            pitch = openingPose.pitch();
        } else {
            ReplayKeyframe firstKeyframe = keyframes.getFirst();
            x = firstKeyframe.x();
            y = firstKeyframe.y();
            z = firstKeyframe.z();
            yaw = firstKeyframe.yaw();
            pitch = firstKeyframe.pitch();
        }

        double offsetBlocks = replayConfig.get().viewerTeleportOffsetBlocks();
        double yawRadians = Math.toRadians(yaw);
        // Facing is (-sin(yaw), cos(yaw)); stepping back is the position minus that, y kept.
        return Optional.of(new Location(world,
                x + Math.sin(yawRadians) * offsetBlocks,
                y,
                z - Math.cos(yawRadians) * offsetBlocks,
                yaw, pitch));
    }

    @Override
    public void leave(@NotNull Player viewer) {
        UUID viewerUniqueIdentifier = viewer.getUniqueId();
        InvestigationReplayImp<?> replay = replaysByViewer.remove(viewerUniqueIdentifier);
        if (replay == null) {
            Messages.send(viewer, MessageKeys.REPLAY_NOT_VIEWING);
            return;
        }

        replay.leaveViewer(viewer);

        ReplayViewerSession session = sessionsByViewer.remove(viewerUniqueIdentifier);
        if (session != null) {
            viewer.setGameMode(session.originalGameMode());
            PluginTeleport.perform(viewer, session.originalLocation());
        }
        sessionsModule.deleteByViewer(viewerUniqueIdentifier);

        Messages.send(viewer, MessageKeys.REPLAY_LEFT);

        if (replay.viewers().isEmpty()) {
            destroyReplay(replay);
        }
    }

    @Override
    public void leaveOnDisconnect(@NotNull Player viewer) {
        UUID viewerUniqueIdentifier = viewer.getUniqueId();
        InvestigationReplayImp<?> replay = replaysByViewer.remove(viewerUniqueIdentifier);
        if (replay == null) {
            return;
        }

        // No packets and no restore: the client is gone. The session row deliberately stays, so
        // the join-side restore puts them back where the command found them.
        replay.dropViewer(viewerUniqueIdentifier);
        sessionsByViewer.remove(viewerUniqueIdentifier);

        if (replay.viewers().isEmpty()) {
            destroyReplay(replay);
        }
    }

    @Override
    public void restoreIfPending(@NotNull Player player) {
        UUID playerUniqueIdentifier = player.getUniqueId();
        sessionsModule.findByViewer(playerUniqueIdentifier).whenComplete((row, lookupFailure) -> {
            if (lookupFailure != null) {
                StyledLog.error(logger, LOG_PREFIX,
                        "Could not look up a pending replay session", lookupFailure);
                return;
            }
            if (row.isEmpty()) {
                return;
            }
            ReplaySessionEntity session = row.get();
            runOnMainThread(() -> restorePendingSession(player, session));
        });
    }

    private void restorePendingSession(@NotNull Player player, @NotNull ReplaySessionEntity session) {
        if (!player.isOnline() || replaysByViewer.containsKey(player.getUniqueId())) {
            return; // gone again, or already watching something new; the row stays for next time
        }

        try {
            player.setGameMode(GameMode.valueOf(session.originalGamemode()));
        } catch (IllegalArgumentException unknownGameMode) {
            StyledLog.warn(logger, LOG_PREFIX,
                    "A stored replay session names an unknown gamemode '" + session.originalGamemode()
                            + "', leaving the player's gamemode as it is");
        }

        World world = plugin.getServer().getWorld(session.worldUniqueIdentifier());
        if (world == null) {
            // A missing world may load later; the row stays so a future join can finish the restore.
            StyledLog.warn(logger, LOG_PREFIX,
                    "The world of a pending replay session is not loaded, the restore stays pending");
            return;
        }

        Location originalLocation = new Location(world,
                session.x(), session.y(), session.z(),
                (float) session.yaw(), (float) session.pitch());
        PluginTeleport.perform(player, originalLocation);

        sessionsModule.deleteByViewer(player.getUniqueId());
        Messages.send(player, MessageKeys.REPLAY_RESTORED);
    }

    @Override
    public boolean isViewing(@NotNull UUID playerUniqueIdentifier) {
        return replaysByViewer.containsKey(playerUniqueIdentifier);
    }

    @Override
    public @NotNull Optional<Replay> getReplayByViewer(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(replaysByViewer.get(playerUniqueIdentifier));
    }

    @Override
    public @NotNull Optional<Replay> getReplayByInvestigation(@NotNull UUID investigationUniqueIdentifier) {
        return Optional.ofNullable(replaysByInvestigation.get(investigationUniqueIdentifier));
    }

    @Override
    public @NotNull Collection<Replay> replays() {
        return List.copyOf(replaysByInvestigation.values());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <ReplayType extends Replay> @NotNull Collection<ReplayType> getReplaysByType(
            @NotNull Class<ReplayType> replayTypeClass
    ) {
        List<Replay> registered = replaysByType.get(replayTypeClass);
        if (registered == null) {
            return List.of();
        }
        synchronized (registered) {
            return (Collection<ReplayType>) List.copyOf(registered);
        }
    }

    @Override
    public boolean shouldHideCorpseFromReplayViewer(@NotNull Player player, @NotNull NPC npc) {
        if (!(replaysByViewer.get(player.getUniqueId()) instanceof MurderInvestigationReplayImp murderReplay)) {
            return false;
        }
        return murderReplay.isCorpseNPC(npc)
                && murderReplay.playheadMs() < murderReplay.deathMomentMs();
    }

    @Override
    public void refreshChunkForViewer(
            @NotNull Player viewer,
            @NotNull UUID worldUniqueIdentifier,
            int chunkX,
            int chunkZ
    ) {
        InvestigationReplayImp<?> replay = replaysByViewer.get(viewer.getUniqueId());
        if (replay != null) {
            replay.refreshActorsInChunk(viewer, worldUniqueIdentifier, chunkX, chunkZ);
        }
    }

    @Override
    public void refreshViewer(@NotNull Player viewer) {
        InvestigationReplayImp<?> replay = replaysByViewer.get(viewer.getUniqueId());
        if (replay != null) {
            replay.refreshViewer(viewer);
        }
    }

    @Override
    public void stopAll() {
        for (InvestigationReplayImp<?> replay : List.copyOf(replaysByInvestigation.values())) {
            stopAndDestroy(replay);
        }
        stopTicker();
    }

    private void stopAndDestroy(@NotNull InvestigationReplayImp<?> replay) {
        for (UUID viewerUniqueIdentifier : List.copyOf(replay.viewers())) {
            stopForViewer(replay, viewerUniqueIdentifier);
        }
        destroyReplay(replay);
    }

    private void stopForViewer(@NotNull InvestigationReplayImp<?> replay, @NotNull UUID viewerUniqueIdentifier) {
        ReplayViewerSession session = sessionsByViewer.remove(viewerUniqueIdentifier);
        replaysByViewer.remove(viewerUniqueIdentifier);

        Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
        if (viewer == null || !viewer.isOnline()) {
            return; // the row stays; the join-side restore finishes the job
        }

        replay.leaveViewer(viewer);
        if (session != null) {
            viewer.setGameMode(session.originalGameMode());
            PluginTeleport.perform(viewer, session.originalLocation());
        }
        // Fired, not joined: the scheduler is dying and a restored player loses nothing if
        // this write is lost - the row only means a second, idempotent restore on join.
        sessionsModule.deleteByViewer(viewerUniqueIdentifier);
    }

    private void destroyReplay(@NotNull InvestigationReplayImp<?> replay) {
        replaysByInvestigation.remove(replay.investigation().uniqueIdentifier(), replay);
        unindexByType(replay);
        replay.destroy();
        if (replaysByInvestigation.isEmpty()) {
            stopTicker();
        }
    }

    /** A freshly built replay whose only would-be viewer is gone has nobody left to play for. */
    private void destroyIfAbandoned(@NotNull MurderInvestigationReplayImp replay) {
        if (replay.viewers().isEmpty()) {
            destroyReplay(replay);
        }
    }

    private void reportBuildFailure(@NotNull Player viewer, @NotNull Throwable buildFailure) {
        Throwable cause = buildFailure.getCause() != null ? buildFailure.getCause() : buildFailure;
        if (!viewer.isOnline()) {
            if (!(cause instanceof IllegalStateException)) {
                StyledLog.error(logger, LOG_PREFIX, "Could not prepare a replay", cause);
            }
            return;
        }
        if (cause instanceof IllegalStateException) {
            Messages.send(viewer, MessageKeys.REPLAY_NOTHING_TO_REPLAY);
        } else {
            StyledLog.error(logger, LOG_PREFIX, "Could not prepare a replay", cause);
            Messages.send(viewer, MessageKeys.REPLAY_FAILED);
        }
    }

    // --- the one scheduler ---

    private void ensureTickerRunning() {
        // isCancelled too, not just null: an uncaught exception in a repeating task makes Bukkit
        // cancel it silently, and a reference to a dead task would freeze every replay for the
        // rest of the session while looking exactly like a running one.
        if (tickTask != null && !tickTask.isCancelled()) {
            return;
        }
        long tickPeriodTicks = replayConfig.get().tickPeriodTicks();
        lastTickNanos = System.nanoTime();
        tickTask = plugin.getServer().getScheduler()
                .runTaskTimer(plugin, this::tickReplays, tickPeriodTicks, tickPeriodTicks);
    }

    private void tickReplays() {
        long nowNanos = System.nanoTime();
        long elapsedRealMs = Math.max(0L, (nowNanos - lastTickNanos) / 1_000_000L);
        lastTickNanos = nowNanos;

        for (InvestigationReplayImp<?> replay : replaysByInvestigation.values()) {
            if (replay.state() != ReplayState.PLAYING) {
                continue;
            }
            try {
                replay.tick(elapsedRealMs);
            } catch (RuntimeException renderFailure) {
                // Contained per replay: rendering one broken frame must never kill the shared
                // scheduler - an escaped exception here cancels the Bukkit task and freezes every
                // replay after it. The broken replay is torn down; its viewers are restored.
                StyledLog.error(logger, LOG_PREFIX,
                        "A replay failed to render and was stopped", renderFailure);
                restoreViewersAndTearDown(replay);
            }
        }
    }

    /** Pulls every viewer out of a broken replay - full restore - then tears it down. */
    private void restoreViewersAndTearDown(@NotNull InvestigationReplayImp<?> replay) {
        for (UUID viewerUniqueIdentifier : List.copyOf(replay.viewers())) {
            Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
            if (viewer != null && viewer.isOnline()) {
                leave(viewer);
            } else {
                replay.dropViewer(viewerUniqueIdentifier);
                sessionsByViewer.remove(viewerUniqueIdentifier);
                replaysByViewer.remove(viewerUniqueIdentifier);
            }
        }
        // leave() of the last online viewer already tore it down; this covers the offline-only case.
        if (replaysByInvestigation.containsValue(replay)) {
            destroyReplay(replay);
        }
    }

    private void stopTicker() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
    }

    // --- the type index ---

    private void indexByType(@NotNull Replay replay) {
        for (Class<? extends Replay> replayType : ClassHierarchy.<Replay>within(Replay.class, replay.getClass())) {
            replaysByType.computeIfAbsent(replayType,
                    _ -> Collections.synchronizedList(new ArrayList<>())).add(replay);
        }
    }

    private void unindexByType(@NotNull Replay replay) {
        for (Class<? extends Replay> replayType : ClassHierarchy.<Replay>within(Replay.class, replay.getClass())) {
            List<Replay> registered = replaysByType.get(replayType);
            if (registered != null) {
                registered.remove(replay);
                if (registered.isEmpty()) {
                    replaysByType.remove(replayType);
                }
            }
        }
    }

    private void runOnMainThread(@NotNull Runnable task) {
        if (plugin.getServer().isPrimaryThread()) {
            task.run();
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, task);
    }
}
