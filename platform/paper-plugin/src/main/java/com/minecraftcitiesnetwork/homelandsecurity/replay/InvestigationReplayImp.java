package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.bukkit.plugin.Plugin;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.InvestigationReplay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayStageComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.NPCReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActorGuidance;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayNavigationContext;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.camera.CameraController;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.CameraActorDirectory;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.ReplayCameraRig;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Playback of an investigation's timeline through packet actors: each tick interpolates every
 * track to the playhead, applies the poses, and fires the one-shot effects of every keyframe the
 * tick crossed - in either direction, because a swing looks like a swing backwards too.
 * <p>
 * {@link ReplayKeyframeEffect#DEATH} is deliberately not fired here. It is a threshold, not a
 * one-shot - crossing it backwards must undo it - and the corpse choreography that hangs off it
 * belongs to the investigation type that has a corpse.
 * <p>
 * <b>Nobody exists on stage before their first recorded moment.</b> The timeline gives every actor
 * an entrance keyframe a few blocks off, timed a walk-in before its first attack, so the actor walks
 * on and arrives exactly on that attack - and until the playhead reaches that keyframe the actor is
 * shown to nobody and driven for nobody. Like the death moment this is a threshold rather than a
 * one-shot: it is held as state ({@link #actorsOnStageByActorUniqueIdentifier}) and compared against
 * every frame, which is what makes a rewind take an actor back off stage instead of leaving it
 * standing there from a forward pass.
 *
 * @param <InvestigationType> the investigation this replay re-enacts
 */
public abstract class InvestigationReplayImp<InvestigationType extends Investigation<?, ?>>
        extends ReplayImp
        implements InvestigationReplay<InvestigationType> {

    private final @NotNull InvestigationType investigation;

    private final @NotNull ReplayTimeline timeline;

    /** One actor per track, keyed by the portrayed player. Iteration order follows the timeline. */
    private final @NotNull Map<UUID, ReplayActor> actorsByActorUniqueIdentifier;

    /**
     * Which actors have walked on, by portrayed player. One set for the whole replay rather than one
     * per viewer, because every viewer shares one playhead: an actor is on stage for everybody or
     * for nobody, and a joiner is caught up to the same answer.
     * <p>
     * Concurrent for the same reason {@code viewers} is: joins and leaves run per-player while a
     * render tick reads and updates this.
     */
    private final @NotNull Set<UUID> actorsOnStageByActorUniqueIdentifier = ConcurrentHashMap.newKeySet();

    /**
     * Everything this replay is made of, indexed by kind: the actors on stage, and the script they
     * walk. Built here rather than handed in because a component manager is scoped to exactly one
     * replay - it is this replay's parts, never a registry of everybody's.
     */
    private final @NotNull ReplayComponentManager components = new ReplayComponentManagerImp();

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplayReconstructionSettings> reconstructionConfig;

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<CameraPathSettings> cameraPathConfig;
    private final @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI;
    private final @NotNull Supplier<ReplayCameraSettings> replayCameraConfig;

    /**
     * The camera machinery, built on first use rather than in the constructor: it captures
     * {@code this} (the actor directory, the playhead), and letting that escape mid-construction
     * is exactly the this-escape the murder subclass's marker seeding goes out of its way to
     * avoid. Nothing needs it before the first join or render tick, both strictly later.
     */
    private @Nullable ReplayCameraRig cameraRig;

    protected InvestigationReplayImp(
            @NotNull InvestigationType investigation,
            @NotNull ReplayTimeline timeline,
            @NotNull Map<UUID, ReplayActor> actorsByActorUniqueIdentifier,
            @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull Supplier<ReplayReconstructionSettings> reconstructionConfig,
            @NotNull Plugin plugin, @NotNull Supplier<CameraPathSettings> cameraPathConfig, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI,
            @NotNull Supplier<ReplayCameraSettings> replayCameraConfig
    ) {
        // The margin and the epsilon are read once because the cut list is built once: it indexes
        // this timeline, which never changes. A '/hs reload' tunes them for the next replay, not
        // for this one.
        super(replayConfig, new ReplayActivityIntervals(
                timeline,
                replayConfig.get().pauseTrimMarginMs(),
                reconstructionConfig.get().activityPositionEpsilonBlocks()));
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.timeline = Objects.requireNonNull(timeline, "timeline");
        this.actorsByActorUniqueIdentifier = new LinkedHashMap<>(actorsByActorUniqueIdentifier);
        this.reconstructionConfig = Objects.requireNonNull(reconstructionConfig, "reconstructionConfig");
        this.plugin = plugin;
        this.cameraPathConfig = cameraPathConfig;
        this.packetEventsAPI = packetEventsAPI;
        this.replayCameraConfig = replayCameraConfig;

        // Registration order is the stage order: actors first, in timeline order, so 'show
        // everything to this viewer' renders them in the same order the join path always did.
        for (ReplayActor actor : this.actorsByActorUniqueIdentifier.values()) {
            components.register(actor);
            // The playhead is born at zero, so only an actor whose track already begins there is on
            // stage before the first render tick - a viewer can join before one has ever run.
            if (entranceMs(actor) <= 0L) {
                actorsOnStageByActorUniqueIdentifier.add(actor.actorUniqueIdentifier());
            }
        }
        // The script too. It has nothing to show and nothing to destroy, but it is what this replay
        // is made of just as much as the actors are, and indexing it here is what lets a screen or
        // a future recorder ask a replay for its parts without knowing where each kind is kept.
        components.register(timeline);
        for (ReplayActorTrack track : timeline.tracks()) {
            components.register(track);
        }
    }

    @Override
    public @NotNull ReplayComponentManager components() {
        return components;
    }

    @Override
    public @NotNull InvestigationType investigation() {
        return investigation;
    }

    /**
     * The case being re-enacted, by its reference - the same string every case screen and message
     * shows, so whoever holds a replay names the case a detective can look up. Plain text, built
     * here rather than from a template: this is the component's identity, read by logs and
     * registries, and it must answer the same with no config loaded and nobody to style it for.
     */
    @Override
    public @NotNull Component name() {
        return Component.text(CaseReference.label(investigation.uniqueIdentifier()));
    }

    @Override
    public @NotNull ReplayTimeline timeline() {
        return timeline;
    }

    @Override
    public long durationMs() {
        return timeline.durationMs();
    }

    public @NotNull Collection<ReplayActor> actors() {
        return actorsByActorUniqueIdentifier.values();
    }

    /**
     * The instant an actor walks on: the first keyframe of its track. The timeline factory puts an
     * entrance there - a few blocks off the actor's first attack, timed a walk-in earlier - so this
     * is the earliest moment the recording can honestly say anything about where the actor was.
     */
    private static long entranceMs(@NotNull ReplayActor actor) {
        return actor.track().keyframes().getFirst().timeMs();
    }

    /**
     * Whether the actor has walked on, as of the last rendered frame. Everything that puts an actor
     * in front of a viewer asks this first: a joining viewer, a chunk-load recovery, a subclass's
     * own join choreography. An actor that has not entered is not missing from the world - it is
     * absent on purpose, and it must not be introduced by anything but its own entrance.
     */
    protected final boolean isOnStage(@NotNull ReplayActor actor) {
        return actorsOnStageByActorUniqueIdentifier.contains(actor.actorUniqueIdentifier());
    }

    /**
     * Puts a viewer inside: renders the scene as the playhead has it now, then adds them to the
     * viewer set so the next tick carries them along - and only then offers the camera seat, so
     * the rig's own "still viewing" checks already answer yes for them.
     */
    public final void joinViewer(@NotNull Player viewer) {
        onViewerJoining(viewer);
        viewers.add(viewer.getUniqueId());
        cameraRig().engageOnJoin(viewer);
    }

    /**
     * Takes a viewer out and puts their view of the world back to normal. Packets only - the
     * manager owns their teleport, gamemode and session row.
     */
    public final void leaveViewer(@NotNull Player viewer) {
        viewers.remove(viewer.getUniqueId());
        onViewerLeaving(viewer);
    }

    /**
     * Drops a disconnected viewer from the set without sending anything - there is no client left
     * to send to. Their session row stays for the join-side restore, which is also what puts a
     * camera-seated viewer back: the seat only ever changed state the session already recorded.
     */
    public final void dropViewer(@NotNull UUID viewerUniqueIdentifier) {
        viewers.remove(viewerUniqueIdentifier);
        if (cameraRig != null) {
            cameraRig.dropSeat(viewerUniqueIdentifier);
        }
    }

    /**
     * Renders the joining viewer's first frame: the stage as it stands, which for the base is every
     * actor that has already walked on, at the playhead. Through the component manager, in
     * registration order, so a joiner is handed the same scene in the same order the join path
     * always used - minus the actors the playhead has not introduced yet, which exist for nobody and
     * must not be conjured by the act of joining. A subclass with real choreography around the join,
     * such as a corpse standing in for a dead victim, overrides and does its own.
     */
    protected void onViewerJoining(@NotNull Player viewer) {
        for (ReplayStageComponent stageComponent : components.getComponentsByType(ReplayStageComponent.class)) {
            if (stageComponent instanceof ReplayActor actor && !isOnStage(actor)) {
                continue;
            }
            if (stageComponent instanceof CameraController) {
                // A seat is permission-gated and parks player state; only the camera rig hands one
                // out. The leave path is not special-cased the same way on purpose - releasing a
                // seat through hideAllFrom is exactly right.
                continue;
            }
            stageComponent.showTo(viewer);
        }
    }

    /** Undoes everything {@link #onViewerJoining(Player)} rendered. The base hides the whole stage. */
    protected void onViewerLeaving(@NotNull Player viewer) {
        components.hideAllFrom(viewer);
    }

    /**
     * Re-renders for one viewer every actor standing in the given chunk. The client silently
     * discards a spawn sent for a chunk it has not loaded yet - a join teleports the viewer and
     * spawns the actors in the same instant, before the scene's chunks have reached the client -
     * and these actors are deliberately outside the NPC registry, so the display listener that
     * recovers corpses on chunk load cannot recover them. This is their recovery.
     */
    public final void refreshActorsInChunk(
            @NotNull Player viewer,
            @NotNull UUID worldUniqueIdentifier,
            int chunkX,
            int chunkZ
    ) {
        if (!isViewer(viewer.getUniqueId()) || !timeline.worldUniqueIdentifier().equals(worldUniqueIdentifier)) {
            return;
        }
        long playheadMs = playheadMs();
        for (ReplayActor actor : actorsByActorUniqueIdentifier.values()) {
            if (!isActorRefreshableFor(actor)) {
                continue;
            }
            Location actorLocation = actor.currentLocation();
            if (actorLocation.getBlockX() >> 4 == chunkX && actorLocation.getBlockZ() >> 4 == chunkZ) {
                actor.spawn(viewer, actor.track().poseAt(playheadMs));
                onActorRefreshed(actor, viewer);
            }
        }
    }

    /**
     * Tears down and re-renders the whole scene for one viewer, exactly as if they had left and
     * rejoined - packets only, the viewer set untouched. The manual recovery behind
     * {@code /hs replay reload}: when a client ended up missing an entity the chunk recovery did
     * not catch, this rebuilds their view from nothing, which trusts no bookkeeping at all.
     */
    public final void refreshViewer(@NotNull Player viewer) {
        if (!isViewer(viewer.getUniqueId())) {
            return;
        }
        // The teardown half releases the camera seat along with everything else (it goes through
        // hideAllFrom), but the rebuild half deliberately does not seat anyone - so a seated
        // viewer is put straight back afterwards. The seat comes back locked to the path: this is
        // a rebuild from nothing, and freecam or a spectate would be trusting state just torn up.
        ReplayCameraRig rig = cameraRig;
        boolean seated = rig != null && rig.isSeated(viewer.getUniqueId());
        onViewerLeaving(viewer);
        onViewerJoining(viewer);
        if (rig != null && seated) {
            rig.reseat(viewer);
        }
    }

    /**
     * Whether a chunk-load recovery may respawn this actor. The base answers for presence alone: an
     * actor that has not reached its entrance was never sent to this viewer, so there is nothing for
     * a chunk load to recover, and recovering it anyway would put a body on stage a whole walk-in
     * early. A subclass with more to say - a dead victim's actor stays down - composes with this.
     */
    protected boolean isActorRefreshableFor(@NotNull ReplayActor actor) {
        return isOnStage(actor);
    }

    /**
     * An actor was just spawned for a viewer who is already inside the replay - a chunk-load
     * recovery, or the actor walking on at its entrance - so whatever rides it needs re-sending.
     */
    protected void onActorRefreshed(@NotNull ReplayActor actor, @NotNull Player viewer) {
    }

    /**
     * An actor just left the stage for a viewer - the playhead reversed back past its entrance -
     * so whatever rode it must come off too. Without this, anything mounted on the body outlives
     * its ride: a passenger whose vehicle is gone does not follow it out, it stays floating where
     * the body stood.
     */
    protected void onActorLeftStage(@NotNull ReplayActor actor, @NotNull Player viewer) {
    }

    @Override
    protected void renderTick(long previousPlayheadMs, long playheadMs) {
        List<Player> onlineViewers = resolveOnlineViewers();
        // One config read per tick, then the same two windows for every actor: a '/hs reload'
        // landing mid-frame must not aim one actor by the old rule and the next by the new one.
        ReplayReconstructionSettings reconstruction = reconstructionConfig.get();
        long authoredFacingWindowMs = reconstruction.authoredFacingWindowMillis();
        long weaponDrawWindowMs = reconstruction.weaponDrawWindowMillis();

        for (ReplayActor actor : actorsByActorUniqueIdentifier.values()) {
            if (!updateStagePresence(actor, playheadMs, onlineViewers)) {
                // Off stage: nobody can see this actor, so nothing is driven for it - no movement,
                // no weapon, no effects. Its keyframes all lie at or after its entrance anyway, so
                // there is nothing here a viewer could be missing.
                continue;
            }

            ReplayActorTrack track = actor.track();
            ReplayPose pose = track.poseAt(playheadMs);
            boolean teleport = crossedTeleportArrival(track, previousPlayheadMs, playheadMs);
            // apply() before the effects, deliberately: the facing (authored, near an effect
            // keyframe) rides the movement packets, so a swing fired below is already aimed at
            // its target when the animation arrives.
            actor.apply(onlineViewers, pose,
                    new ReplayActorGuidance(navigationContext(track, playheadMs),
                            authoredFacingKeyframe(track, playheadMs, authoredFacingWindowMs)),
                    teleport, direction());
            actor.setDrawingWeapon(onlineViewers, isLaunchAhead(track, playheadMs, weaponDrawWindowMs));

            fireCrossedEffects(actor, track, previousPlayheadMs, playheadMs, onlineViewers);
        }

        // The camera rides the frame the actors just rendered - forward, reverse and scrubs alike.
        cameraRig().tick(playheadMs);
    }

    /**
     * Walks an actor on or off as the frame crosses its entrance instant, and answers whether it is
     * on stage now.
     * <p>
     * A threshold, not a one-shot, and read exactly the way the corpse's death moment is: the wanted
     * answer is compared against what the last frame had, so crossing forwards spawns the actor,
     * crossing backwards despawns it, and a frame that changes nothing sends nothing at all. Every
     * online viewer at once - the playhead is shared, so the cast on stage is the same for all of
     * them.
     */
    private boolean updateStagePresence(
            @NotNull ReplayActor actor,
            long playheadMs,
            @NotNull List<Player> onlineViewers
    ) {
        UUID actorUniqueIdentifier = actor.actorUniqueIdentifier();
        boolean shouldBeOnStage = playheadMs >= entranceMs(actor);
        if (shouldBeOnStage == actorsOnStageByActorUniqueIdentifier.contains(actorUniqueIdentifier)) {
            return shouldBeOnStage;
        }

        if (shouldBeOnStage) {
            actorsOnStageByActorUniqueIdentifier.add(actorUniqueIdentifier);
            ReplayPose entrancePose = actor.track().poseAt(playheadMs);
            for (Player viewer : onlineViewers) {
                actor.spawn(viewer, entrancePose);
                // The body is new to this client, so anything mounted on it - a role label - has to
                // be sent again to land on the ride.
                onActorRefreshed(actor, viewer);
            }
        } else {
            actorsOnStageByActorUniqueIdentifier.remove(actorUniqueIdentifier);
            for (Player viewer : onlineViewers) {
                // Whatever rides the body comes off first: a passenger does not leave with its
                // vehicle, it is left behind floating where the body was.
                onActorLeftStage(actor, viewer);
                actor.despawn(viewer);
            }
        }
        return shouldBeOnStage;
    }

    /**
     * The keyframe segment the playhead sits in on this track, empty outside the track's range
     * or on a single-keyframe track. Ordered by timeline time regardless of playback direction -
     * the actor's route cache depends on one segment meaning one route both ways.
     */
    private static @NotNull Optional<ReplayNavigationContext> navigationContext(@NotNull ReplayActorTrack track, long playheadMs) {
        List<ReplayKeyframe> keyframes = track.keyframes();
        for (int index = 0; index + 1 < keyframes.size(); index++) {
            ReplayKeyframe from = keyframes.get(index);
            ReplayKeyframe to = keyframes.get(index + 1);
            if (playheadMs >= from.timeMs() && playheadMs <= to.timeMs()) {
                return Optional.of(new ReplayNavigationContext(from, to, playheadMs));
            }
        }
        return Optional.empty();
    }

    /**
     * Whether one of this actor's projectile launches lies just ahead of the playhead in the
     * playback direction - the window in which the shooter visibly draws the weapon. Strictly
     * ahead, so the instant the launch fires the draw ends and the release reads as the shot.
     *
     * @param weaponDrawWindowMs how long before a launch the weapon comes up, from the
     *                           reconstruction config - roughly a full bow draw
     */
    private boolean isLaunchAhead(@NotNull ReplayActorTrack track, long playheadMs, long weaponDrawWindowMs) {
        for (ReplayKeyframe keyframe : track.keyframes()) {
            if (!keyframe.effects().contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH)) {
                continue;
            }
            long untilLaunchMs = direction() == PlaybackDirection.FORWARD
                    ? keyframe.timeMs() - playheadMs
                    : playheadMs - keyframe.timeMs();
            if (untilLaunchMs > 0 && untilLaunchMs <= weaponDrawWindowMs) {
                return true;
            }
        }
        return false;
    }

    /**
     * The actor's own effect keyframe nearest to the playhead, when one lies within the facing
     * window - its authored look faces the victim or attacker by construction, so it outranks the
     * direction of travel. Absolute distance, so the override works identically in reverse.
     *
     * @param authoredFacingWindowMs how close the playhead must sit to the moment for its recorded
     *                               look to win, from the reconstruction config
     */
    private static @NotNull Optional<ReplayKeyframe> authoredFacingKeyframe(
            @NotNull ReplayActorTrack track,
            long playheadMs,
            long authoredFacingWindowMs
    ) {
        ReplayKeyframe nearest = null;
        long nearestDistanceMs = Long.MAX_VALUE;
        for (ReplayKeyframe keyframe : track.keyframes()) {
            if (keyframe.effects().isEmpty()) {
                continue;
            }
            long distanceMs = Math.abs(keyframe.timeMs() - playheadMs);
            if (distanceMs <= authoredFacingWindowMs && distanceMs < nearestDistanceMs) {
                nearest = keyframe;
                nearestDistanceMs = distanceMs;
            }
        }
        return Optional.ofNullable(nearest);
    }

    /**
     * Whether the tick crossed a keyframe the actor must snap into rather than walk towards. The
     * actor's own distance check catches the rest - a scrub or a lag spike that jumped further
     * than walking can honestly show.
     */
    private static boolean crossedTeleportArrival(@NotNull ReplayActorTrack track, long previousPlayheadMs, long playheadMs) {
        for (ReplayKeyframe keyframe : track.keyframes()) {
            if (keyframe.isTeleportArrival() && isCrossed(keyframe.timeMs(), previousPlayheadMs, playheadMs)) {
                return true;
            }
        }
        return false;
    }

    private void fireCrossedEffects(
            @NotNull ReplayActor actor,
            @NotNull ReplayActorTrack track,
            long previousPlayheadMs,
            long playheadMs,
            @NotNull List<Player> onlineViewers
    ) {
        for (ReplayKeyframe keyframe : track.keyframes()) {
            if (!isCrossed(keyframe.timeMs(), previousPlayheadMs, playheadMs)) {
                continue;
            }
            fireEffectsOf(actor, keyframe, onlineViewers);
        }
    }

    private void fireEffectsOf(@NotNull ReplayActor actor, @NotNull ReplayKeyframe keyframe, @NotNull List<Player> onlineViewers) {
        for (ReplayKeyframeEffect effect : keyframe.effects()) {
            if (effect == ReplayKeyframeEffect.DEATH) {
                continue; // a threshold, not a one-shot; the murder subclass choreographs it
            }
            if (effect == ReplayKeyframeEffect.SWING
                    && keyframe.effects().contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH)) {
                // A bow release is not a punch: the draw-and-release of the launch is the
                // whole gesture, and an arm swing on top would read as a melee jab.
                continue;
            }
            if (effect == ReplayKeyframeEffect.PROJECTILE_LAUNCH) {
                keyframe.projectileShot().ifPresent(shot -> actor.playProjectileLaunch(onlineViewers, shot));
            } else {
                actor.playEffect(onlineViewers, effect);
            }
        }
    }

    /**
     * Whether an instant lies in the interval one tick swept: {@code (previous, now]} going
     * forward, {@code [now, previous)} going backward - half-open on the side the playhead came
     * from, so no instant fires twice across consecutive ticks.
     */
    protected static boolean isCrossed(long timeMs, long previousPlayheadMs, long playheadMs) {
        if (playheadMs > previousPlayheadMs) {
            return timeMs > previousPlayheadMs && timeMs <= playheadMs;
        }
        if (playheadMs < previousPlayheadMs) {
            return timeMs >= playheadMs && timeMs < previousPlayheadMs;
        }
        return false;
    }

    /** The viewers as online players, resolved once per tick. */
    protected final @NotNull List<Player> resolveOnlineViewers() {
        List<Player> onlineViewers = new ArrayList<>(viewers.size());
        for (UUID viewerUniqueIdentifier : viewers) {
            Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
            if (viewer != null && viewer.isOnline()) {
                onlineViewers.add(viewer);
            }
        }
        return onlineViewers;
    }

    @Override
    public void destroy() {
        for (UUID viewerUniqueIdentifier : List.copyOf(viewers)) {
            Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
            if (viewer != null && viewer.isOnline()) {
                onViewerLeaving(viewer);
            }
        }
        viewers.clear();

        // One call for every kind of component the replay holds, so nothing here has to know which
        // kinds those are - a stage component is released, a script component has nothing to release.
        // The camera controller, when one was planned, is one of them: destroyAll releases every seat.
        components.destroyAll();
        if (cameraRig != null) {
            cameraRig.destroy();
        }
        markStopped();
    }

    /**
     * The camera machinery of this replay - the lazy path plan, the controller, the seats. Built
     * on first use (see the field note); every caller before the replay exists is a caller that
     * cannot exist.
     */
    public final @NotNull ReplayCameraRig cameraRig() {
        ReplayCameraRig rig = cameraRig;
        if (rig == null) {
            rig = new ReplayCameraRig(
                    plugin, plugin.getLogger(), cameraPathConfig, packetEventsAPI,
                    replayCameraConfig,
                    timeline,
                    viewers::contains,
                    components::register,
                    new StageActorDirectory(),
                    this::playheadMs);
            cameraRig = rig;
        }
        return rig;
    }

    /**
     * The replay's own presence bookkeeping, answered in the camera's terms. Watchability reuses
     * {@link #isActorRefreshableFor} deliberately - "may a chunk load respawn this actor" and "may
     * a client camera stare through it" are the same question, entrance thresholds and the murder
     * subclass's dead victim included, and answering it twice would let the two drift.
     */
    private final class StageActorDirectory implements CameraActorDirectory {

        @Override
        public @NotNull OptionalInt entityIdOf(@NotNull UUID actorUniqueIdentifier) {
            return actorsByActorUniqueIdentifier.get(actorUniqueIdentifier)
                    instanceof NPCReplayActor<?> npcActor
                    ? OptionalInt.of(npcActor.npcEntityId())
                    : OptionalInt.empty();
        }

        @Override
        public boolean isOnStage(@NotNull UUID actorUniqueIdentifier) {
            ReplayActor actor = actorsByActorUniqueIdentifier.get(actorUniqueIdentifier);
            return actor != null && isActorRefreshableFor(actor);
        }

        @Override
        public @NotNull Optional<Location> locationOf(@NotNull UUID actorUniqueIdentifier) {
            ReplayActor actor = actorsByActorUniqueIdentifier.get(actorUniqueIdentifier);
            return actor != null ? Optional.of(actor.currentLocation()) : Optional.empty();
        }
    }
}
