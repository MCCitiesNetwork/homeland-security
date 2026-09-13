package net.democracycraft.homelandSecurity.internal.gameplay.replay;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.EntityCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.replay.MurderInvestigationReplay;
import net.democracycraft.homelandSecurity.api.gameplay.replay.PlaybackDirection;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayActor;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayReconstructionConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.marker.MurderReplayMarkers;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.marker.NextAttackerResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The murder replay: the fight re-enacted around the one moment that defines the case, the
 * killing blow.
 * <p>
 * The death moment splits the timeline for the corpse. Strictly before it the viewers see the
 * victim's actor walking and the corpse hidden; from it onward they see the corpse and no actor.
 * Crossing it in either direction swaps the two - for the whole replay at once, not per viewer,
 * because every viewer shares one playhead. Leaving always puts the corpse back: the replay
 * borrowed the world's normal state and must return it.
 */
public class MurderInvestigationReplayImp
        extends InvestigationReplayImp<MurderInvestigation>
        implements MurderInvestigationReplay {

    private final long deathMomentMs;

    /** The victim's track: the death anchor, and the vantage the manager teleports viewers to. */
    private final @NotNull ReplayActorTrack victimTrack;

    /** The victim's actor, or null when the timeline carries no track for them. */
    private final @Nullable ReplayActor victimActor;

    /** Which side of the death moment the last rendered frame sat on. Shared by all viewers. */
    private boolean corpseShownToViewers;

    /** The floating role labels over the actors, and the moving 'Next to attack' line. */
    private final @NotNull MurderReplayMarkers markers;

    /** Who attacks next at any playhead position, prebuilt from the timeline's attack keyframes. */
    private final @NotNull NextAttackerResolver nextAttackerResolver;

    /** The kind this component is, built once: {@code homelandsecurity:replay_murder}. */
    private final @NotNull NamespacedKey namespacedKey;

    /** For asking the scene manager whether this case's corpse exists outside the replay at all. */
    private final @NotNull HomelandSecurity plugin;

    public MurderInvestigationReplayImp(
            @NotNull MurderInvestigation investigation,
            @NotNull ReplayTimeline timeline,
            @NotNull Map<UUID, ReplayActor> actorsByActorUniqueIdentifier,
            @NotNull Supplier<ReplayConfig> replayConfig,
            @NotNull Supplier<ReplayReconstructionConfig> reconstructionConfig,
            @NotNull HomelandSecurity plugin
    ) {
        super(investigation, timeline, actorsByActorUniqueIdentifier, replayConfig, reconstructionConfig, plugin);

        this.plugin = plugin;
        this.namespacedKey = new NamespacedKey(plugin, "replay_murder");

        ReplayActorTrack deathTrack = findDeathTrack(timeline);
        this.victimTrack = deathTrack != null ? deathTrack : timeline.getTracks().getFirst();
        // Clamped into the playable range: the strict-ascending nudge can push the DEATH keyframe
        // one millisecond past the duration, and a death moment the clamped playhead can never
        // reach would leave the victim's actor standing at the end with no corpse ever appearing.
        this.deathMomentMs = Math.min(
                deathTrack != null ? findDeathMomentMs(deathTrack) : timeline.getDurationMs(),
                timeline.getDurationMs());
        this.victimActor = actorsByActorUniqueIdentifier.get(victimTrack.getActorUniqueIdentifier());
        // The playhead is born at zero, so the corpse starts hidden unless the death is at zero too.
        this.corpseShownToViewers = deathMomentMs <= 0;

        this.markers = new MurderReplayMarkers(replayConfig, plugin);
        markers.attachTo(actorsByActorUniqueIdentifier, victimTrack.getActorUniqueIdentifier());
        this.nextAttackerResolver = NextAttackerResolver.fromTimeline(timeline);
        // Seed the line for frame zero: a viewer can join before the first render tick runs. The
        // playhead is born at 0 running FORWARD (see ReplayImp), spelled literally here because
        // reading it through the getters would let 'this' escape mid-construction.
        markers.setNextAttacker(nextAttackerResolver.nextAttacker(0L, PlaybackDirection.FORWARD));
    }

    /** The track carrying the {@link ReplayKeyframeEffect#DEATH} keyframe - the victim's. */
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

    /**
     * What kind of replay this is. This one run of it is {@code getUniqueIdentifier}, and the case
     * it re-enacts is {@code getName()} - three different questions, three different answers.
     */
    @Override
    public @NotNull NamespacedKey getNamespaceKey() {
        return namespacedKey;
    }

    /**
     * What this replay is, in one line. Deliberately says only what the reconstruction can stand
     * behind - a re-enactment of one case - and names nobody: a victim's or a suspect's name here
     * would read as a finding, and the case screens are where those belong.
     */
    @Override
    public @NotNull Component getDescription() {
        return Component.text("A re-enactment of the killing in case "
                + CaseReference.of(getInvestigation().getUniqueIdentifier()));
    }

    @Override
    public long getDeathMomentMs() {
        return deathMomentMs;
    }

    public @NotNull ReplayActorTrack getVictimTrack() {
        return victimTrack;
    }

    /**
     * Whether the given packet NPC is this case's corpse. Compared through the corpse's already
     * built NPC - a corpse whose body was never spawned cannot be the NPC somebody else is holding.
     */
    public boolean isCorpseNPC(@NotNull PacketNPC packetNPC) {
        if (!(getInvestigation().getCorpse() instanceof EntityCorpse<?> entityCorpse)) {
            return false;
        }
        NPC spawnedNPC = entityCorpse.getSpawnedNPC();
        return spawnedNPC != null
                && (spawnedNPC == packetNPC || spawnedNPC.getUniqueIdentifier().equals(packetNPC.getUniqueIdentifier()));
    }

    @Override
    protected void renderTick(long previousPlayheadMs, long playheadMs) {
        super.renderTick(previousPlayheadMs, playheadMs);

        // Every tick, cheaply: a binary search here, and the coordinator no-ops (and sends
        // nothing) while the answer has not changed.
        markers.setNextAttacker(nextAttackerResolver.nextAttacker(playheadMs, getDirection()));
        // And, for each actor, whether the fight is over as far as they are concerned: they threw
        // an attack at some point and the playhead is strictly past the last of them. Strictly,
        // because an actor swinging at this very instant is not done yet. Direction-free on
        // purpose - it is a fact about where the playhead sits, so rewinding takes it back off by
        // itself. The coordinator no-ops while the answer is unchanged, so this may run every tick.
        for (ReplayActor actor : getActors()) {
            UUID actorUniqueIdentifier = actor.getActorUniqueIdentifier();
            OptionalLong lastAttackTimeMs = nextAttackerResolver.lastAttackTimeMs(actorUniqueIdentifier);
            markers.setNoMoreActions(actorUniqueIdentifier,
                    lastAttackTimeMs.isPresent() && playheadMs > lastAttackTimeMs.getAsLong());
        }

        boolean shouldShowCorpse = playheadMs >= deathMomentMs;
        if (shouldShowCorpse == corpseShownToViewers) {
            return;
        }
        corpseShownToViewers = shouldShowCorpse;

        Corpse<?> corpse = getInvestigation().getCorpse();
        for (Player viewer : resolveOnlineViewers()) {
            if (shouldShowCorpse) {
                corpse.spawn(viewer);
                if (victimActor != null) {
                    victimActor.despawn(viewer);
                }
                // The label must not outlive its ride: destroying the actor's entity client-side
                // would leave the display dismounted and frozen wherever the death happened.
                markers.hideVictimMarkerFrom(viewer);
            } else {
                corpse.despawn(viewer);
                // Alive again, but only as far back as the victim's own entrance: rewinding past
                // the death moment and past the walk-on in one frame must not put the body back
                // before the story introduced it. The entrance handles the rest on the way in.
                if (victimActor != null && isOnStage(victimActor)) {
                    victimActor.spawn(viewer, victimTrack.poseAt(playheadMs));
                    // The respawned NPC keeps its entity id, so the remount lands on the same ride.
                    markers.showVictimMarkerTo(viewer);
                }
            }
        }
    }

    /**
     * A joining viewer sees the playhead's side of the death moment: before it the corpse is
     * hidden and every actor that has walked on walks; from it onward the corpse stays and the
     * victim's actor does not spawn - the victim is dead at this point of the story.
     */
    @Override
    protected void onViewerJoining(@NotNull Player viewer) {
        boolean beforeDeath = getPlayheadMs() < deathMomentMs;
        if (beforeDeath) {
            getInvestigation().getCorpse().despawn(viewer);
            // The base skips the actors that have not reached their entrance yet.
            super.onViewerJoining(viewer);
        }
        for (ReplayActor actor : getActors()) {
            // Two separate reasons an actor is not on stage for this viewer: the victim is dead by
            // now, and anyone whose entrance is still ahead has not walked on at all.
            boolean onStage = isOnStage(actor) && (beforeDeath || actor != victimActor);
            if (!onStage) {
                continue;
            }
            if (!beforeDeath) {
                actor.spawn(viewer, actor.getTrack().poseAt(getPlayheadMs()));
            }
            // Markers after actors, and only for the actors this viewer actually has: a marker
            // rides its actor as a passenger, so one shown for a body the client does not have
            // hangs in the air with nothing to ride - which is exactly what a viewer saw around
            // an actor still waiting for its entrance.
            markers.showMarkerTo(actor.getActorUniqueIdentifier(), viewer);
        }
    }

    /**
     * A dead victim's actor stays down: the chunk-load recovery must not resurrect it. Composed
     * with the base's answer, which keeps an actor that has not walked on yet out of the world for
     * the same reason - the recovery restores what a viewer should be seeing, never more.
     */
    @Override
    protected boolean isActorRefreshableFor(@NotNull ReplayActor actor) {
        return super.isActorRefreshableFor(actor)
                && (actor != victimActor || getPlayheadMs() < deathMomentMs);
    }

    /** The respawned NPC kept its entity id, so the label remounts onto the same ride. */
    @Override
    protected void onActorRefreshed(@NotNull ReplayActor actor, @NotNull Player viewer) {
        markers.refreshMarkerFor(actor.getActorUniqueIdentifier(), viewer);
    }

    /** The ride is leaving: its label comes off with it rather than staying behind in the air. */
    @Override
    protected void onActorLeftStage(@NotNull ReplayActor actor, @NotNull Player viewer) {
        markers.hideMarkerFrom(actor.getActorUniqueIdentifier(), viewer);
    }

    /**
     * Leaving puts the world back to how it is for everyone who never watched: actors gone, and the
     * corpse only where a corpse actually exists. That is the scene's call, not the replay's - a
     * live scene has a body lying in it, and a case already solved or gone cold had its scene torn
     * down and the body with it. Spawning unconditionally here resurrected the corpse of a solved
     * case for every viewer, and with nothing owning it any more, nothing ever took it away again.
     */
    @Override
    protected void onViewerLeaving(@NotNull Player viewer) {
        markers.hideFrom(viewer);
        super.onViewerLeaving(viewer);

        if (plugin.getCrimeSceneManager().isSceneActive(getInvestigation())) {
            getInvestigation().getCorpse().spawn(viewer);
        } else {
            getInvestigation().getCorpse().despawn(viewer);
        }
    }

    @Override
    public void destroy() {
        // The per-viewer hides run inside super.destroy() via onViewerLeaving; this catches the
        // bookkeeping for viewers who were offline at destruction and releases the markers for good.
        super.destroy();
        markers.destroy();

        // The replay's own death-moment crossing lazily rebuilt the corpse NPC to show the body
        // appear. When a live scene owns the corpse that is its NPC and stays; when none does, the
        // rebuilt body is the replay's to take back down, or it lingers for every viewer who was
        // offline when the replay ended. Same tolerance as scene teardown: a corpse that never
        // spawned must not stop the rest.
        if (!plugin.getCrimeSceneManager().isSceneActive(getInvestigation())) {
            try {
                getInvestigation().getCorpse().destroy();
            } catch (Exception corpseAlreadyGone) {
                // never built, or an admin already deleted it
            }
        }
    }

    @Override
    protected void onFrozenAtEnd() {
        for (Player viewer : resolveOnlineViewers()) {
            Messages.send(viewer, MessageKeys.REPLAY_FINISHED);
        }
    }
}
