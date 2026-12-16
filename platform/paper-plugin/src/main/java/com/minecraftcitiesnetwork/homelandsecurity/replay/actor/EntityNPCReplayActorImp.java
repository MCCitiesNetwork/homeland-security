package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import java.util.function.Supplier;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.EntityNPCReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.EntityNPC;
import org.bukkit.Location;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * The animal actor: the wolf that was killed, the horse that was shot. A murder case's victim is
 * not always a person - {@code TameableCorpse} exists for exactly that - and a replay of such a
 * case has to put the animal itself on stage rather than a human stand-in wearing its name.
 * <p>
 * The body is a real server-side entity, invisible by default and shown per viewer, so every
 * placement the resolution decides is applied by moving that entity: there is no per-viewer
 * movement packet to send and no reason to want one, because every viewer of a replay shares one
 * playhead and therefore sees the animal in the same place anyway.
 * <p>
 * The weapon half of an actor means nothing here and is a no-op throughout - an animal's attack is
 * its own animation, not a held item - which is exactly why the actor kinds are separate types.
 * <p>
 * Nothing constructs one of these yet: the murder replay currently re-enacts human victims only.
 * It takes its body already built rather than spawning one, so whoever wires it up decides whether
 * that body belongs in the {@code NPCManager} - a replay actor generally must not, since a
 * registered NPC is world furniture that gets shown to players who are not watching the replay.
 *
 * @param <EntityType> the Bukkit entity type being portrayed
 */
public class EntityNPCReplayActorImp<EntityType extends Entity>
        extends NPCReplayActorImp<EntityNPC<EntityType>>
        implements EntityNPCReplayActor<EntityType> {

    /** Names this kind of component: the animal-bodied actor, as opposed to the player-bodied one. */
    private static final @NotNull String COMPONENT_KEY = "replay_actor_entity";

    /**
     * @param npc             the body, already spawned and hidden from everyone
     * @param track           the keyframes the animal walks
     * @param plugin          for the scheduler, the pathfinder and the reloadable config
     * @param displayNameText what the marker over the animal reads - its own name where it had
     *                        one, its species otherwise. Raw text, never a styled component
     */
    public EntityNPCReplayActorImp(
            @NotNull EntityNPC<EntityType> npc,
            @NotNull ReplayActorTrack track,
            @NotNull Plugin plugin, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI, @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfig, @NotNull Supplier<PathfindingService> pathfindingService,
            @NotNull String displayNameText
    ) {
        super(npc, track, plugin, packetEventsAPI, replayConfig, replayActorPhysicsConfig, pathfindingService, COMPONENT_KEY, displayNameText);
    }

    /**
     * The entity's live position, not the one it was spawned at: {@code NPCImp} answers the
     * construction location for good, and this body is moved by teleporting it.
     */
    @Override
    public @NotNull Location currentLocation() {
        return npc().entity().getLocation();
    }

    @Override
    protected void renderSpawn(
            @NotNull Player viewer,
            @NotNull Location placement,
            @NotNull ReplayPose pose
    ) {
        // The placement is where the resolution already has the animal, so this teleport is a
        // no-move for every viewer after the first and the honest grounding for the first.
        npc().entity().teleport(placement);
        npc().spawn(viewer);
    }

    @Override
    protected void renderTeleport(@NotNull Collection<Player> viewers, @NotNull Location destination) {
        npc().entity().teleport(destination);
    }

    @Override
    protected void renderRelativeMove(
            @NotNull Collection<Player> viewers,
            @NotNull Location destination,
            double deltaX,
            double deltaY,
            double deltaZ
    ) {
        // A real entity has no relative-move packet of its own: the server moves it and tells the
        // clients. The deltas are the packet body's business; this one walks to the absolute, and
        // the client interpolates between placements exactly as it does for any moving mob.
        npc().entity().teleport(destination);
    }

    @Override
    protected void renderRotation(@NotNull Collection<Player> viewers, float yawDegrees, float pitchDegrees) {
        npc().entity().setRotation(yawDegrees, pitchDegrees);
    }

    @Override
    protected void renderHeldItem(@NotNull Collection<Player> viewers, byte @NotNull [] heldItemBytes) {
        // Deliberately nothing: an animal has no hand to put the recorded weapon in. The base
        // still tracks the change, so this costs one ignored call per item change and no packets.
    }

    @Override
    public void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing) {
        // Deliberately nothing, for the same reason: there is no bow for an animal to draw.
    }

    @Override
    public void playProjectileLaunch(@NotNull Collection<Player> viewers, @NotNull ReplayProjectileShot projectileShot) {
        // An animal fires nothing: see playEffect.
    }

    @Override
    public void playEffect(@NotNull Collection<Player> viewers, @NotNull ReplayKeyframeEffect effect) {
        switch (effect) {
            case HURT -> playHurtFlash();
            case DEATH -> settleIntoRestingPose(viewers);
            case SWING, PROJECTILE_LAUNCH -> {
                // An animal neither swings a held weapon nor fires anything. Its own attack
                // animation is not something the protocol lets us play on demand, so the honest
                // render of one of these is nothing at all rather than a borrowed human gesture.
            }
        }
    }

    /**
     * The red damage flash, which a real entity gets from the server rather than from a crafted
     * packet. Living bodies only - a non-living portrayal (an armour stand stand-in) has no such
     * animation and simply does not flash.
     */
    private void playHurtFlash() {
        if (npc().entity() instanceof LivingEntity livingEntity) {
            livingEntity.playHurtAnimation(0.0F);
        }
    }

    /**
     * The animal's death: dropped onto whatever ground is below it, then laid down where the
     * species has a resting pose at all.
     * <p>
     * Species flags only, exactly as the pet corpses do it, and for the same reason: most mobs
     * have no client rendering for the generic entity poses, so setting one would change nothing
     * on screen. The horse family and the llamas have no resting pose in the API and stay standing.
     */
    private void settleIntoRestingPose(@NotNull Collection<Player> viewers) {
        settleOntoGround(viewers);
        switch (npc().entity()) {
            case Cat cat -> {
                cat.setLyingDown(true);
                cat.setHeadUp(false);
            }
            case Sittable sittable -> sittable.setSitting(true);
            default -> {
                // Standing is the best this species offers.
            }
        }
    }
}
