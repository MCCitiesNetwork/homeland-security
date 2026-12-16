package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.PacketNPC;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.PacketPlayerReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.StoredItems;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketFanout;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketNPCFactory;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PlayerSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The human actor: a packet-spawned player clone wearing the portrayed player's skin and name,
 * swinging their recorded weapon. This is what a suspect or a human victim is re-enacted as.
 * <p>
 * Everything about <em>where</em> the body belongs - the routed walk, the ground, the walls, the
 * look - lives in {@link NPCReplayActorImp}. What is left here is what only a player body can do:
 * render itself as per-viewer packets, hold and swing an item, draw a bow, fire a projectile and
 * fall into a corpse pose.
 * <p>
 * Rendered entirely through per-viewer packets, so the actor is invisible to anyone it was not
 * spawned for - which is why its NPC is deliberately kept out of the {@code NPCManager}.
 */
public class ReplayActorImp extends NPCReplayActorImp<PacketNPC> implements PacketPlayerReplayActor {

    /** Names this kind of component: the player-bodied actor, as opposed to any other actor kind. */
    private static final @NotNull String COMPONENT_KEY = "replay_actor_player";

    /** The same body the base holds, kept at its own type for the bulk per-viewer packet sends. */
    private final @NotNull ReplayActorNPCImp actorNpc;

    /** Last drawing state sent, so the per-tick drive only pays for changes. */
    private boolean drawingWeapon;

    public ReplayActorImp(
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull ReplayActorTrack track,
            @NotNull Plugin plugin, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPISupplier,
            @NotNull Supplier<ReplaySettings> replayConfigSupplier, @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfigSupplier,
            @NotNull Supplier<PathfindingService> pathfindingServiceSupplier
    ) {
        // The body has to exist before the base constructor runs, and it is needed here after it -
        // hence the hop through a private constructor rather than building it twice.
        this(new ReplayActorNPCImp(playerSnapshot, plugin, packetEventsAPISupplier), playerSnapshot, track, plugin, packetEventsAPISupplier,
                replayConfigSupplier, replayActorPhysicsConfigSupplier, pathfindingServiceSupplier);
    }

    private ReplayActorImp(
            @NotNull ReplayActorNPCImp npc,
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull ReplayActorTrack track,
            @NotNull Plugin plugin, @NotNull Supplier<PacketEventsAPI<?>> packetEventsAPI, @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull Supplier<ReplayActorPhysicsSettings> replayActorPhysicsConfig, @NotNull Supplier<PathfindingService> pathfindingService
    ) {
        super(npc, track, plugin, packetEventsAPI, replayConfig, replayActorPhysicsConfig, pathfindingService, COMPONENT_KEY,
                displayNameTextOf(playerSnapshot, track, plugin));
        this.actorNpc = npc;
    }

    /**
     * The live display name's text when the portrayed player is online, the snapshot's profile
     * name otherwise. Raw text only - the nickname carries over, its styling deliberately does
     * not, so a chat plugin's colours never leak into the marker, whose look belongs to the config
     * templates alone.
     */
    private static @NotNull String displayNameTextOf(
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull ReplayActorTrack track,
            @NotNull Plugin plugin
    ) {
        Player portrayedPlayer = plugin.getServer().getPlayer(track.actorUniqueIdentifier());
        return portrayedPlayer != null
                ? PlainTextComponentSerializer.plainText().serialize(portrayedPlayer.displayName())
                : playerSnapshot.profile().getName();
    }

    @Override
    protected void renderSpawn(
            @NotNull Player viewer,
            @NotNull Location placement,
            @NotNull ReplayPose pose
    ) {
        actorNpc.setCurrentLocation(placement);
        actorNpc.spawn(viewer);
        actorNpc.setEquipment(viewer, Map.of(EquipmentSlot.MAIN_HAND, packetItem(pose.heldItemBytes())));
    }

    @Override
    protected void renderTeleport(@NotNull Collection<Player> viewers, @NotNull Location destination) {
        actorNpc.teleportAll(viewers, destination);
    }

    @Override
    protected void renderRelativeMove(
            @NotNull Collection<Player> viewers,
            @NotNull Location destination,
            double deltaX,
            double deltaY,
            double deltaZ
    ) {
        // A packet body walks by delta: the destination only carries the look for it.
        actorNpc.moveRelativeAll(viewers, deltaX, deltaY, deltaZ,
                destination.getYaw(), destination.getPitch());
    }

    @Override
    protected void renderRotation(@NotNull Collection<Player> viewers, float yawDegrees, float pitchDegrees) {
        actorNpc.setRotationAll(viewers, yawDegrees, pitchDegrees);
    }

    @Override
    protected void renderHeldItem(@NotNull Collection<Player> viewers, byte @NotNull [] heldItemBytes) {
        actorNpc.setEquipmentAll(viewers, Map.of(EquipmentSlot.MAIN_HAND, packetItem(heldItemBytes)));
    }

    @Override
    public void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing) {
        if (this.drawingWeapon == drawing) {
            return;
        }
        this.drawingWeapon = drawing;
        actorNpc.setDrawingWeaponAll(viewers, drawing);
    }

    @Override
    public void playEffect(@NotNull Collection<Player> viewers, @NotNull ReplayKeyframeEffect effect) {
        // Facing is not sent here: the render tick applies the authored facing (through the
        // apply() call that precedes effect firing) before any effect goes out, so a swing or a
        // launch is already aimed at its target when its animation packet arrives.
        switch (effect) {
            case SWING -> actorNpc.swingMainArmAll(viewers);
            case HURT -> actorNpc.playDamageFlashAll(viewers);
            case PROJECTILE_LAUNCH -> {
                // Needs its shot: playProjectileLaunch.
            }
            case DEATH -> settleIntoCorpsePose(viewers);
        }
    }

    @Override
    public void playProjectileLaunch(@NotNull Collection<Player> viewers, @NotNull ReplayProjectileShot projectileShot) {
        launchProjectile(viewers, projectileShot);
    }

    /**
     * The fallen pose; the murder replay usually swaps the actor for the corpse instead. The body
     * is dropped onto whatever ground is below it first - a floating corpse reads as a rendering
     * bug, not a death.
     */
    private void settleIntoCorpsePose(@NotNull Collection<Player> viewers) {
        settleOntoGround(viewers);
        for (Player viewer : viewers) {
            actorNpc.setPose(viewer, EntityPose.SLEEPING);
        }
    }

    /**
     * Spawns a short-lived packet projectile flying from the actor's eyes to the recorded target,
     * destroyed again once its recorded flight time is up.
     */
    private void launchProjectile(@NotNull Collection<Player> viewers, @NotNull ReplayProjectileShot projectileShot) {
        if (viewers.isEmpty()) {
            return;
        }

        Location launch = currentLocation().add(0.0D, physicsConfig.get().eyeHeightBlocks(), 0.0D);
        double deltaX = projectileShot.targetX() - launch.getX();
        double deltaY = projectileShot.targetY() - launch.getY();
        double deltaZ = projectileShot.targetZ() - launch.getZ();
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        if (distance < 1.0E-3) {
            return;
        }

        if (projectileShot.isFirearm()) {
            drawTracer(viewers, launch, deltaX / distance, deltaY / distance, deltaZ / distance, distance);
            return;
        }

        int flightTicks = Math.max(1, projectileShot.flightTicks());
        double blocksPerTick = Math.min(distance / flightTicks,
                physicsConfig.get().maxProjectileVelocityBlocksPerTick());
        Vector3d velocity = new Vector3d(
                deltaX / distance * blocksPerTick,
                deltaY / distance * blocksPerTick,
                deltaZ / distance * blocksPerTick
        );
        float yaw = (float) Math.toDegrees(Math.atan2(-deltaX, deltaZ));
        float pitch = (float) Math.toDegrees(-Math.asin(deltaY / distance));

        int projectileEntityId = ThreadLocalRandom.current().nextInt(1000000, 2000000);
        UUID projectileUniqueIdentifier = UUID.randomUUID();
        EntityType projectileEntityType = projectileTypeOf(projectileShot.projectileBytes());

        PacketEventsAPI<?> packetEvents = packetEventsAPI.get();
        PacketFanout.send(packetEvents, viewers, PacketNPCFactory.createProjectileSpawnPacket(
                projectileEntityId, projectileUniqueIdentifier, projectileEntityType, launch, yaw, pitch, velocity));
        PacketFanout.send(packetEvents, viewers,
                PacketNPCFactory.createVelocityPacket(projectileEntityId, velocity));

        List<UUID> viewerUniqueIdentifiers = viewers.stream().map(Player::getUniqueId).toList();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            List<Player> stillOnline = new ArrayList<>(viewerUniqueIdentifiers.size());
            for (UUID viewerUniqueIdentifier : viewerUniqueIdentifiers) {
                Player viewer = plugin.getServer().getPlayer(viewerUniqueIdentifier);
                if (viewer != null && viewer.isOnline()) {
                    stillOnline.add(viewer);
                }
            }
            PacketFanout.send(packetEvents, stillOnline,
                    PacketNPCFactory.createDestroyPacket(projectileEntityId));
        }, flightTicks);
    }

    /**
     * A gun shot drawn as a line of particles from the muzzle to where it landed, with a puff at
     * the muzzle. Not a moving entity: a bullet is not an item to render, and the protocol caps a
     * spawn packet's velocity at about 3.9 blocks a tick, which would have it crawl. One packet
     * per particle per viewer, so the spacing is the cost.
     */
    private void drawTracer(@NotNull Collection<Player> viewers, @NotNull Location muzzle,
                            double directionX, double directionY, double directionZ, double distance) {
        ReplaySettings config = replayConfig.get();
        PacketEventsAPI<?> packetEvents = packetEventsAPI.get();

        Optional<ParticleType<?>> flash = config.drawsFirearmMuzzleFlash()
                ? particleNamed(config.firearmMuzzleFlashParticle())
                : Optional.empty();
        if (flash.isPresent()) {
            PacketFanout.send(packetEvents, viewers, PacketNPCFactory.createParticlePacket(
                    flash.orElseThrow(), muzzle.getX() + directionX * 0.5D, muzzle.getY() + directionY * 0.5D, muzzle.getZ() + directionZ * 0.5D));
        }

        Optional<ParticleType<?>> tracerType = config.drawsFirearmTracer()
                ? particleNamed(config.firearmTracerParticle())
                : Optional.empty();
        if (tracerType.isEmpty()) {
            return;
        }
        ParticleType<?> tracer = tracerType.orElseThrow();
        double spacing = config.firearmTracerSpacingBlocks();
        for (double along = spacing; along < distance; along += spacing) {
            PacketFanout.send(packetEvents, viewers, PacketNPCFactory.createParticlePacket(
                    tracer, muzzle.getX() + directionX * along, muzzle.getY() + directionY * along, muzzle.getZ() + directionZ * along));
        }
    }

    /** A particle by its Minecraft name, empty for an unknown one - a misspelt name draws nothing rather than something else. */
    private static @NotNull Optional<ParticleType<?>> particleNamed(@NotNull String name) {
        return Optional.ofNullable(ParticleTypes.getByName(name.contains(":") ? name : "minecraft:" + name));
    }

    /**
     * The packet entity a recorded projectile item renders as. Arrows and anything unrecognisable
     * fly as arrows - the honest default for a reconstructed shot.
     */
    private static @NotNull EntityType projectileTypeOf(byte @NotNull [] projectileBytes) {
        Material material = StoredItems.read(projectileBytes).getType();
        return switch (material) {
            case SNOWBALL -> EntityTypes.SNOWBALL;
            case EGG -> EntityTypes.EGG;
            case ENDER_PEARL -> EntityTypes.ENDER_PEARL;
            case TRIDENT -> EntityTypes.TRIDENT;
            case SPECTRAL_ARROW -> EntityTypes.SPECTRAL_ARROW;
            default -> EntityTypes.ARROW;
        };
    }

    private static @NotNull ItemStack packetItem(byte @NotNull [] itemBytes) {
        return SpigotConversionUtil.fromBukkitItemStack(StoredItems.read(itemBytes));
    }
}
