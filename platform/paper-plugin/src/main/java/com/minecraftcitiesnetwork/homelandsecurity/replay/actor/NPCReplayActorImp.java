package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.NPCReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActorGuidance;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayNavigationContext;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.EntityNPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Everything an actor does that has nothing to do with what its body is made of: identity, the
 * walk from one keyframe to the next, and the three resolutions that turn an interpolated pose
 * into an honest placement in a real world.
 * <p>
 * A subclass supplies the body and the four render hooks that put a placement on screen. It is
 * split this way because the resolution is the hard, world-reading, bug-prone part and it is
 * identical for every kind of actor - a re-enacted player and a re-enacted wolf fall off the same
 * ledge the same way - while the transport is completely different: a packet clone is driven by
 * per-viewer movement packets, a real entity by moving the entity itself.
 * <p>
 * The actor remembers the last placement and held item it applied, so a tick that changes nothing
 * sends nothing. Movement is a relative move while the step is small enough to walk honestly and
 * a teleport when it is not - because the timeline says so, or because the gap between two
 * rendered placements outgrew what walking (and the relative-move packet) can carry.
 * <p>
 * Three resolutions sit between the interpolated pose and the render, all on the main thread
 * (render ticks run there, and the probes read live blocks):
 * <ul>
 *     <li><b>Vertical:</b> {@link ActorVerticalMotion} replaces the lerp Y with standing, hopping
 *     and falling against the real ground, so actors never float between keyframes.</li>
 *     <li><b>Walls:</b> {@link ActorWallGuard} vetoes a destination standing inside a block -
 *     pathless lerp motion can cut through a wall the recorded player walked around, and the
 *     actor holds at the wall instead until the pose comes out the other side.</li>
 *     <li><b>Facing:</b> {@link ReplayFacingResolver} points a moving actor along its travel and
 *     lets a keyframe's authored look win near an effect - so walks look like walks and swings
 *     aim at their target.</li>
 * </ul>
 *
 * @param <NPCType> the kind of body this actor wears
 */
public abstract class NPCReplayActorImp<NPCType extends NPC> implements NPCReplayActor<NPCType> {

    private final @NotNull NPCType npc;

    private final @NotNull ReplayActorTrack track;

    protected final @NotNull Plugin plugin;
    protected final @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI;
    protected final @NotNull Supplier<ReplaySettings> replayConfig;
    protected final @NotNull Supplier<PathfindingService> pathfindingService;

    protected final @NotNull World world;

    /**
     * The physics dials, always read through the supplier and never captured as a value:
     * {@code /hs reload} swaps the config instance, and an actor holding the old one would keep
     * falling by yesterday's gravity until the server restarted.
     */
    protected final @NotNull Supplier<ReplayActorPhysicsSettings> physicsConfig;

    /** This actor's own identity as a replay component - not the player or animal it portrays. */
    private final @NotNull UUID componentUniqueIdentifier = UUID.randomUUID();

    /** Names the KIND of component this is; the identity above names this one instance. */
    private final @NotNull NamespacedKey namespacedKey;

    /**
     * Captured once at construction: the portrayed player's or animal's name as raw text. A marker
     * riding the body hides the vanilla name tag; this stands in for it.
     */
    private final @NotNull String displayNameText;

    private final @NotNull ActorVerticalMotion verticalMotion;

    private final ActorVerticalMotion.@NotNull GroundProbe groundProbe = this::probeGroundColumn;

    private final ActorWallGuard.@NotNull BlockCollisionProbe wallCollisionProbe = this::probeCollisionTop;

    /** What the viewers last saw: resolved Y and the facing actually sent, not the raw pose. */
    protected record AppliedPlacement(double x, double y, double z, float yawDegrees, float pitchDegrees) {
    }

    private @Nullable AppliedPlacement lastApplied;

    /**
     * The pose the last {@link #apply} was driven with. Kept alongside {@link #lastApplied}, which
     * only carries where that pose <em>resolved</em> to, because {@link #showTo(Player)} has to
     * render the actor as it stands right now without being told the playhead - and a placement
     * alone cannot say what is in the actor's hand. Null until the first drive.
     */
    private @Nullable ReplayPose lastAppliedPose;

    private byte @Nullable [] lastAppliedHeldItemBytes;

    /**
     * Routed polylines per segment, keyed by the segment's earlier keyframe instant - unique
     * within the track and direction-independent, so one cached route serves forward and reverse
     * alike. An empty list is a cached miss: no walkable route exists, the straight line stands,
     * and the search is never repeated. Concurrent because the pathfinder completes off-main.
     */
    private final @NotNull Map<Long, List<Location>> routesBySegmentStart = new ConcurrentHashMap<>();

    private final @NotNull Set<Long> pendingRouteRequests = ConcurrentHashMap.newKeySet();

    /**
     * @param npc             the body, already built: the subclass constructs it before calling up
     * @param track           the keyframes this actor walks
     * @param plugin          for the scheduler, the pathfinder and the reloadable config
     * @param componentKey    the key value naming this KIND of actor, such as
     *                        {@code replay_actor_player}
     * @param displayNameText the portrayed name as raw text, never a styled component
     */
    protected NPCReplayActorImp(
            @NotNull NPCType npc,
            @NotNull ReplayActorTrack track,
            @NotNull Plugin plugin, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI, @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfig, @NotNull Supplier<PathfindingService> pathfindingService,
            @NotNull String componentKey,
            @NotNull String displayNameText
    ) {
        this.npc = npc;
        this.track = track;
        this.plugin = plugin;
        this.packetEventsAPI = packetEventsAPI;
        this.replayConfig = replayConfig;
        this.pathfindingService = pathfindingService;
        this.world = npc.world();
        this.physicsConfig = replayActorPhysicsConfig;
        this.verticalMotion = new ActorVerticalMotion(physicsConfig);
        this.namespacedKey = HomelandSecurityNamespacedKey.of(componentKey);
        this.displayNameText = displayNameText;
    }

    @Override
    public @NotNull NPCType npc() {
        return npc;
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return componentUniqueIdentifier;
    }

    @Override
    public @NotNull UUID actorUniqueIdentifier() {
        return track.actorUniqueIdentifier();
    }

    @Override
    public @NotNull NamespacedKey namespaceKey() {
        return namespacedKey;
    }

    /*
     * Plain text on purpose. Nothing renders these to a player today - the name a viewer reads
     * floats on the marker, which is built from its own config template - so putting them in
     * config would add a key nobody reads. The day a screen shows a component's own name, it
     * brings a template with it.
     */

    @Override
    public @NotNull Component name() {
        return Component.text(displayNameText);
    }

    @Override
    public @NotNull Component description() {
        return Component.text("A replay actor re-enacting " + displayNameText);
    }

    @Override
    public @NotNull String displayNameText() {
        return displayNameText;
    }

    @Override
    public @NotNull ReplayActorTrack track() {
        return track;
    }

    /**
     * The body's client-side entity id. Answered here rather than by each actor because the id is
     * the same idea for every body, it just lives somewhere different: a packet NPC mints its own,
     * a real entity carries the one the server gave it.
     */
    @Override
    public int npcEntityId() {
        return switch (npc) {
            case PacketNPC packetNPC -> packetNPC.entityId();
            case EntityNPC<?> entityNPC -> entityNPC.entity().getEntityId();
            default -> throw new IllegalStateException(
                    "No client-side entity id known for NPC kind " + npc.getClass().getName()
                            + "; teach NPCReplayActorImp#getNpcEntityId how to read it.");
        };
    }

    @Override
    public @NotNull Location currentLocation() {
        return npc.location();
    }

    /**
     * The body's own viewer set, not a copy of it. Every render path here goes through the body -
     * {@link #spawn} renders through {@code renderSpawn}, which spawns the NPC, and {@link #despawn}
     * despawns it - so the body already knows who is being shown this actor. A second set kept here
     * could only ever drift from that one.
     */
    @Override
    public @NotNull Collection<UUID> viewers() {
        return npc.viewers();
    }

    @Override
    public void destroy() {
        npc.destroy();
    }

    @Override
    public void despawn(@NotNull Player viewer) {
        npc.despawn(viewer);
    }

    /** The generic hide, for whoever holds this as a stage component rather than as an actor. */
    @Override
    public void hideFrom(@NotNull Player viewer) {
        despawn(viewer);
    }

    /**
     * The generic show: the actor as it stands right now, for whoever holds it as a stage component
     * and has no playhead to hand. It renders from the last pose the replay drove the actor with -
     * placement from {@link #lastApplied}, held item from that pose - which is exactly the frame
     * every other viewer is already looking at.
     * <p>
     * Before the first drive there is no such pose, and the honest stand-in is the track's
     * <em>first</em> keyframe: the actor has not moved yet, so where its track begins is where it
     * is. That agrees with {@link #spawn(Player, ReplayPose)} at playhead zero, since a track clamps
     * to its first keyframe for any earlier instant.
     * <p>
     * {@link #spawn(Player, ReplayPose)} stays the replay's own entry point, because a replay does
     * know the playhead and can name the exact instant it wants rendered.
     */
    @Override
    public void showTo(@NotNull Player viewer) {
        spawn(viewer, lastAppliedPose != null
                ? lastAppliedPose
                : track.poseAt(track.keyframes().getFirst().timeMs()));
    }

    @Override
    public void spawn(@NotNull Player viewer, @NotNull ReplayPose pose) {
        // A joiner must see the actor exactly where every other viewer already has it - the
        // resolved placement - not the raw lerp pose, whose Y may float mid-air. Only the first
        // spawn ever grounds from scratch.
        Location placement = lastApplied != null
                ? new Location(world, lastApplied.x(), lastApplied.y(), lastApplied.z(),
                lastApplied.yawDegrees(), lastApplied.pitchDegrees())
                : groundedSpawnLocation(pose);
        renderSpawn(viewer, placement, pose);
    }

    @Override
    public void apply(
            @NotNull Collection<Player> viewers,
            @NotNull ReplayPose pose,
            @NotNull ReplayActorGuidance guidance,
            boolean teleport,
            @NotNull PlaybackDirection playbackDirection
    ) {
        // Recorded before any of the early returns below: those mean nothing changed, so this pose
        // is still what the viewers are looking at, and a later showTo must render it.
        this.lastAppliedPose = pose;

        // One snapshot of the dials for the whole tick: a reload landing between the wall check
        // and the fall it turns into must not be judged by two different rule sets.
        ReplayActorPhysicsSettings physics = physicsConfig.get();

        // Where the actor should be this tick: the routed point along the segment's walkable way
        // when a route is known, the pose's straight line until then. This is what makes an actor
        // move like a mob - the timeline says where and when, the route says HOW.
        RoutedPoint routed = routedPosition(pose, guidance.navigation(), physics);

        // Horizontal distance only: during a long fall the lerp Y legitimately runs many blocks
        // above the falling actor, and including it here would misread every such tick as a jump.
        double teleportSnapDistance = physics.teleportSnapDistanceBlocks();
        AppliedPlacement previous = lastApplied;
        boolean discontinuity = teleport
                || previous == null
                || Math.hypot(routed.x() - previous.x(), routed.z() - previous.z()) > teleportSnapDistance;
        if (discontinuity) {
            // Falling momentum and the ground window must not carry across a jump - the resolver
            // re-keys at the destination.
            verticalMotion.reset();
        }

        // The horizontal destination is decided BEFORE the vertical resolution, and this order is
        // load-bearing: the vertical resolver carries per-actor state keyed on the column it was
        // last handed. Give it a column the actor is not in - the far side of a wall it is being
        // held against - and it reads no ground there, starts falling, and the actor sinks into
        // the floor and then snaps away somewhere. Resolve the column the actor actually occupies.
        double stepX = routed.x();
        double stepY = routed.y();
        double stepZ = routed.z();
        boolean heldAtWall = false;

        if (previous != null && !discontinuity) {
            double referenceY = previous.y();
            boolean blocked = ActorWallGuard.destinationBlocked(stepX, referenceY, stepZ,
                    physics.hopThresholdBlocks(), wallCollisionProbe)
                    || longStepCrossesAWall(stepX - previous.x(), stepZ - previous.z(),
                            stepX, referenceY, stepZ, physics);
            if (blocked) {
                // A low obstacle is climbed rather than held at - a player auto-steps and hops
                // fences, and an actor pressed against a garden wall forever reads stuck.
                OptionalDouble climbTop = probeGroundColumn(
                        stepX, referenceY + wallClimbProbeAboveBlocks(physics), stepZ);
                if (climbTop.isPresent()
                        && climbTop.getAsDouble() > referenceY + 0.05D
                        && climbTop.getAsDouble() - referenceY <= physics.maxWallClimbBlocks()) {
                    stepY = climbTop.getAsDouble();
                    verticalMotion.resetTo(climbTop.getAsDouble());
                } else {
                    // Nothing walkable that way: stand where the actor already is, in its own
                    // column, and keep it grounded there. The timeline moves on behind the wall;
                    // its arrival keyframe is what finally places the actor, as a teleport.
                    heldAtWall = true;
                    stepX = previous.x();
                    stepY = previous.y();
                    stepZ = previous.z();
                }
            }
        }

        double resolvedY = verticalMotion.resolveY(stepX, stepY, stepZ, groundProbe);

        // A discontinuity's leap is not travel - zero deltas make the facing fall back to the
        // recorded look instead of pointing the actor along the scrub.
        double deltaX = previous == null || discontinuity ? 0.0D : stepX - previous.x();
        double deltaY = previous == null || discontinuity ? 0.0D : resolvedY - previous.y();
        double deltaZ = previous == null || discontinuity ? 0.0D : stepZ - previous.z();

        boolean falling = verticalMotion.isFalling();
        ReplayFacing facing = guidance.authoredFacing()
                .map(authored -> ReplayFacingResolver.resolve(
                        physics,
                        new ReplayFacing(authored.yaw(), authored.pitch()),
                        deltaX,
                        deltaZ,
                        falling,
                        playbackDirection,
                        pose.yaw(),
                        pose.pitch()))
                .orElseGet(() -> ReplayFacingResolver.resolve(
                        physics,
                        deltaX,
                        deltaZ,
                        falling,
                        playbackDirection,
                        pose.yaw(),
                        pose.pitch()));

        boolean heldItemChanged = lastAppliedHeldItemBytes == null
                || !Arrays.equals(lastAppliedHeldItemBytes, pose.heldItemBytes());
        boolean positionChanged = lastApplied == null
                || lastApplied.x() != stepX
                || lastApplied.y() != resolvedY
                || lastApplied.z() != stepZ;
        boolean facingChanged = lastApplied == null
                || lastApplied.yawDegrees() != facing.yawDegrees()
                || lastApplied.pitchDegrees() != facing.pitchDegrees();

        if (!discontinuity && !heldItemChanged && !positionChanged && !facingChanged) {
            return;
        }

        if (heldItemChanged) {
            renderHeldItem(viewers, pose.heldItemBytes());
            lastAppliedHeldItemBytes = pose.heldItemBytes().clone();
        }

        Location placement = new Location(world, stepX, resolvedY, stepZ,
                facing.yawDegrees(), facing.pitchDegrees());

        if (discontinuity
                || Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ) > teleportSnapDistance) {
            // The second condition is a guard for a vertical resolution jump outgrowing the
            // packet; it cannot happen through walking, whose per-axis deltas stay tiny.
            renderTeleport(viewers, placement);
            verticalMotion.resetTo(resolvedY);
        } else if (heldAtWall) {
            // Standing against the wall, in its own column and on its own ground: only the look
            // goes out, because a player pressed against a wall keeps looking around. The
            // timeline runs on behind the wall - what finally places this actor is the arrival
            // keyframe, which reaches the teleport branch above as the discontinuity it is.
            if (deltaY != 0.0D) {
                // Its own column can still move under it - a floor breaking, a fall landing - so
                // the vertical resolution is sent even while the walk is refused.
                renderRelativeMove(viewers, placement, 0.0D, deltaY, 0.0D);
            } else if (facingChanged) {
                renderRotation(viewers, facing.yawDegrees(), facing.pitchDegrees());
            }
            lastApplied = new AppliedPlacement(stepX, resolvedY, stepZ,
                    facing.yawDegrees(), facing.pitchDegrees());
            return;
        } else if (positionChanged) {
            renderRelativeMove(viewers, placement, deltaX, deltaY, deltaZ);
        } else if (facingChanged) {
            renderRotation(viewers, facing.yawDegrees(), facing.pitchDegrees());
        }
        lastApplied = new AppliedPlacement(stepX, resolvedY, stepZ,
                facing.yawDegrees(), facing.pitchDegrees());
    }

    /*
     * The render hooks: everything above decides WHERE the body belongs, and these four put it
     * there. They are the whole difference between one actor kind and the next.
     */

    /**
     * Renders the body to one viewer at the placement the resolution chose - which is where every
     * other viewer already has it, not the raw pose.
     *
     * @param pose the pose the placement came from, for anything the body wants off it that the
     *             placement does not carry, such as the held item
     */
    protected abstract void renderSpawn(
            @NotNull Player viewer,
            @NotNull Location placement,
            @NotNull ReplayPose pose
    );

    /** Snaps the body to a placement for every viewer: a scrub, a jump, a step too big to walk. */
    protected abstract void renderTeleport(@NotNull Collection<Player> viewers, @NotNull Location destination);

    /**
     * The walked step. Both the destination and the deltas that reach it are handed over because
     * the two body kinds need different halves of that: a packet clone sends the delta, a real
     * entity is moved to the absolute.
     */
    protected abstract void renderRelativeMove(
            @NotNull Collection<Player> viewers,
            @NotNull Location destination,
            double deltaX,
            double deltaY,
            double deltaZ
    );

    /** Turns the body on the spot - body and head together - with the position untouched. */
    protected abstract void renderRotation(@NotNull Collection<Player> viewers, float yawDegrees, float pitchDegrees);

    /**
     * Puts the recorded main-hand item on the body. A body that cannot hold anything ignores this;
     * the change tracking above still runs, so nothing is sent twice either way.
     */
    protected abstract void renderHeldItem(@NotNull Collection<Player> viewers, byte @NotNull [] heldItemBytes);

    /**
     * Drops the body onto whatever ground the probe finds below it and re-keys the vertical state
     * there, answering the placement it settled on - empty when it was already grounded, or when
     * no ground could be read at all. A body must lie on something: an actor that died airborne
     * reads as a rendering bug rather than a death.
     */
    protected final @NotNull Optional<Location> settleOntoGround(@NotNull Collection<Player> viewers) {
        Location current = currentLocation();
        OptionalDouble ground = groundProbe.groundYAt(current.getX(), current.getY(), current.getZ());
        if (ground.isEmpty() || Math.abs(ground.getAsDouble() - current.getY()) <= 1.0E-3) {
            return Optional.empty();
        }
        Location grounded = new Location(world, current.getX(), ground.getAsDouble(), current.getZ(),
                current.getYaw(), current.getPitch());
        renderTeleport(viewers, grounded);
        verticalMotion.resetTo(ground.getAsDouble());
        if (lastApplied != null) {
            lastApplied = new AppliedPlacement(lastApplied.x(), ground.getAsDouble(), lastApplied.z(),
                    lastApplied.yawDegrees(), lastApplied.pitchDegrees());
        }
        return Optional.of(grounded);
    }

    /** A resolved per-tick position: the routed way when known, the straight lerp until then. */
    private record RoutedPoint(double x, double y, double z) {
    }

    /**
     * Where the actor belongs this tick: the point at the playhead's fraction of the way along
     * the segment's routed polyline - around walls and through doors, the way a mob would walk
     * it - or the pose's straight lerp while no route is known yet. Routes are resolved lazily,
     * at render time, against a world whose chunks the watching viewers keep loaded: resolving
     * them at timeline-build time was exactly what made every route fail over cold chunks and
     * every actor cut flat straight lines through everything.
     */
    private @NotNull RoutedPoint routedPosition(
            @NotNull ReplayPose pose,
            @NotNull Optional<ReplayNavigationContext> navigation,
            @NotNull ReplayActorPhysicsSettings physics
    ) {
        if (navigation.isEmpty() || navigation.orElseThrow().toKeyframe().isTeleportArrival()) {
            return new RoutedPoint(pose.x(), pose.y(), pose.z());
        }
        ReplayNavigationContext context = navigation.orElseThrow();
        ReplayKeyframe from = context.fromKeyframe();
        ReplayKeyframe to = context.toKeyframe();
        double straightDistance = Math.sqrt(
                (to.x() - from.x()) * (to.x() - from.x())
                        + (to.y() - from.y()) * (to.y() - from.y())
                        + (to.z() - from.z()) * (to.z() - from.z()));
        if (straightDistance < physics.routeMinDistanceBlocks()) {
            return new RoutedPoint(pose.x(), pose.y(), pose.z());
        }

        List<Location> route = routesBySegmentStart.get(from.timeMs());
        if (route == null) {
            // Route still resolving (milliseconds): stand at the departure rather than lerp
            // straight - a moment of stillness is honest, a step through a wall is not.
            requestRoute(from, to);
            return new RoutedPoint(from.x(), from.y(), from.z());
        }
        if (route.isEmpty()) {
            // No walkable way exists - the target is enclosed, or beyond the search budget. The
            // actor does not ghost through the world to get there: it waits at the departure and
            // is MOVED to the arrival on its instant - the jump renders as the teleport it is,
            // through the honest-step check in apply().
            return context.progress() < 1.0D
                    ? new RoutedPoint(from.x(), from.y(), from.z())
                    : new RoutedPoint(to.x(), to.y(), to.z());
        }
        return pointAlongRoute(from, route, to, context.progress());
    }

    private void requestRoute(@NotNull ReplayKeyframe from, @NotNull ReplayKeyframe to) {
        if (!pendingRouteRequests.add(from.timeMs())) {
            return;
        }
        pathfindingService.get()
                .findPath(
                        new Location(world, from.x(), from.y(), from.z()),
                        new Location(world, to.x(), to.y(), to.z()))
                .whenComplete((waypoints, searchFailure) -> {
                    // Failure caches as a miss too: retrying a search that just failed every
                    // render tick would hammer the pathfinder for the same answer.
                    routesBySegmentStart.put(from.timeMs(),
                            searchFailure != null || waypoints == null ? List.of() : waypoints);
                    pendingRouteRequests.remove(from.timeMs());
                });
    }

    /**
     * The point at {@code fraction} of the arc length along from - waypoints - to. A pure
     * function of the fraction, so the same playhead instant lands on the same point from either
     * playback direction, exactly like the track's own interpolation contract.
     */
    private static @NotNull RoutedPoint pointAlongRoute(
            @NotNull ReplayKeyframe from,
            @NotNull List<Location> waypoints,
            @NotNull ReplayKeyframe to,
            double fraction
    ) {
        List<double[]> points = new ArrayList<>(waypoints.size() + 2);
        points.add(new double[]{from.x(), from.y(), from.z()});
        for (Location waypoint : waypoints) {
            points.add(new double[]{waypoint.getX(), waypoint.getY(), waypoint.getZ()});
        }
        points.add(new double[]{to.x(), to.y(), to.z()});

        double totalLength = 0.0D;
        double[] segmentLengths = new double[points.size() - 1];
        for (int index = 0; index < segmentLengths.length; index++) {
            double[] a = points.get(index);
            double[] b = points.get(index + 1);
            segmentLengths[index] = Math.sqrt(
                    (b[0] - a[0]) * (b[0] - a[0])
                            + (b[1] - a[1]) * (b[1] - a[1])
                            + (b[2] - a[2]) * (b[2] - a[2]));
            totalLength += segmentLengths[index];
        }
        if (totalLength <= 1.0E-6D) {
            return new RoutedPoint(to.x(), to.y(), to.z());
        }

        double remaining = Math.clamp(fraction, 0.0D, 1.0D) * totalLength;
        for (int index = 0; index < segmentLengths.length; index++) {
            if (remaining <= segmentLengths[index]) {
                double along = segmentLengths[index] <= 1.0E-9D ? 0.0D : remaining / segmentLengths[index];
                double[] a = points.get(index);
                double[] b = points.get(index + 1);
                return new RoutedPoint(
                        a[0] + (b[0] - a[0]) * along,
                        a[1] + (b[1] - a[1]) * along,
                        a[2] + (b[2] - a[2]) * along);
            }
            remaining -= segmentLengths[index];
        }
        return new RoutedPoint(to.x(), to.y(), to.z());
    }

    /**
     * Whether a long step's midpoint sits inside a block: both endpoints of a two-block running
     * stride can be in open air with a one-block wall between them, and the destination check
     * alone would sail the actor through it.
     */
    private boolean longStepCrossesAWall(
            double deltaX,
            double deltaZ,
            double destinationX,
            double destinationY,
            double destinationZ,
            @NotNull ReplayActorPhysicsSettings physics
    ) {
        if (Math.hypot(deltaX, deltaZ) <= physics.midpointCheckStepBlocks() || lastApplied == null) {
            return false;
        }
        return ActorWallGuard.destinationBlocked(
                (lastApplied.x() + destinationX) / 2.0D,
                (lastApplied.y() + destinationY) / 2.0D,
                (lastApplied.z() + destinationZ) / 2.0D,
                physics.hopThresholdBlocks(),
                wallCollisionProbe);
    }

    /**
     * Where the climb probe keys: a block above the climb ceiling, so the probe's own upward reach
     * carries the top of its scan window past the highest ledge the actor is allowed onto. Derived
     * from the two dials it has to agree with rather than configured as a third - a third one
     * could only ever be set into disagreement with them.
     */
    private static double wallClimbProbeAboveBlocks(@NotNull ReplayActorPhysicsSettings physics) {
        return Math.max(0.0D,
                physics.maxWallClimbBlocks() + 1.0D - physics.groundProbeScanAboveBlocks());
    }

    /** The first-ever spawn: no applied placement exists yet, so ground the raw pose statelessly. */
    private @NotNull Location groundedSpawnLocation(@NotNull ReplayPose pose) {
        return new Location(world, pose.x(),
                surfaceGroundedY(pose.x(), pose.y(), pose.z()),
                pose.z(), pose.yaw(), pose.pitch());
    }

    /**
     * The spawn's Y: the local surface at or ABOVE the pose first, the ordinary downward
     * grounding only as a fallback. A reconstructed position half a block inside a building
     * grounds downward into whatever hollow the column hides - a basement, a cave - and the
     * replay opens underground. The recorded player stood on the surface, so the surface above is
     * the honest answer; on ordinary open ground the scan's first candidate is the floor directly
     * underfoot and nothing changes. A pose floating in open air matches no surface here and
     * falls back to the fallback, whose own miss leaves the recorded Y for gravity to bring down.
     */
    private double surfaceGroundedY(double x, double poseY, double z) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        if (world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            OptionalDouble surfaceTop = ColumnSurfaceScan.lowestSurfaceAtOrAbove(
                    x, poseY, z, physicsConfig.get(),
                    world.getMinHeight(), world.getMaxHeight() - 1,
                    this::collisionBoxesAt);
            if (surfaceTop.isPresent()) {
                return surfaceTop.getAsDouble();
            }
        }
        return verticalMotion.initialGroundedY(x, poseY, z, groundProbe);
    }

    /**
     * The live-world ground probe: where a body keyed at {@code fromY} rests in this column,
     * scanning down from just above the current feet. The whole scan is real collision-shape
     * arithmetic, point-sampled at the actor's own (x, z) - see {@link ColumnSurfaceScan} - so a
     * bottom slab answers {@code 64.5}, a carpet {@code 64.0625}, each half of a stair its own
     * height, and a partial block overhead no longer poisons the column into reading as ground
     * two storeys down. Judging cells by {@code Material} flags instead was how actors sank
     * through slab floors and froze at carpets; the snapshot pathfinder keeps its deliberate
     * whole-block model, but a probe placing a body may not.
     * <p>
     * Main thread only. An unloaded chunk answers empty rather than sync-loading - a replay probe
     * must never be the thing that pages world in.
     */
    private @NotNull OptionalDouble probeGroundColumn(double x, double fromY, double z) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            return OptionalDouble.empty();
        }
        return ColumnSurfaceScan.restingSurface(
                x, fromY, z, physicsConfig.get(),
                world.getMinHeight(), world.getMaxHeight() - 1,
                this::collisionBoxesAt);
    }

    /**
     * The wall guard's block reader: the world-space top of the block's collision shape, empty
     * when the block collides with nothing. Read off {@code getCollisionShape()}, never the
     * outline bounding box - the two differ exactly where it matters, a fence colliding half a
     * block above its visible top - and taken over the whole cell rather than point-sampled,
     * because for walls the cautious reading is the one that holds.
     * <p>
     * Same honesty rules as the ground probe: main thread only, and an unloaded chunk answers
     * empty - which the guard treats as passable - rather than sync-loading, because a replay
     * must never be the thing that pages world in.
     */
    private @NotNull OptionalDouble probeCollisionTop(int blockX, int blockY, int blockZ) {
        if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            return OptionalDouble.empty();
        }
        double top = Double.NEGATIVE_INFINITY;
        for (BoundingBox box : collisionBoxesAt(blockX, blockY, blockZ)) {
            top = Math.max(top, blockY + box.getMaxY());
        }
        return top == Double.NEGATIVE_INFINITY ? OptionalDouble.empty() : OptionalDouble.of(top);
    }

    /**
     * The one place the scans touch live blocks: the collision boxes of the block at a cell, in
     * the block-local coordinates {@code Block#getCollisionShape()} answers. Callers have already
     * checked the chunk is loaded - the column never leaves it.
     */
    private @NotNull Collection<BoundingBox> collisionBoxesAt(int blockX, int blockY, int blockZ) {
        return world.getBlockAt(blockX, blockY, blockZ).getCollisionShape().getBoundingBoxes();
    }
}
