package net.democracycraft.homelandSecurity.internal.gameplay.replay.actor;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleType;
import com.github.retrooper.packetevents.protocol.particle.type.ParticleTypes;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.PacketPlayerReplayActor;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import net.democracycraft.homelandSecurity.api.util.npc.PacketNPC;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.util.npc.PacketFanout;
import net.democracycraft.homelandSecurity.internal.util.npc.PacketNPCFactory;
import net.democracycraft.homelandSecurity.internal.util.npc.PlayerSnapshot;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
    private static final String COMPONENT_KEY = "replay_actor_player";

    /** The same body the base holds, kept at its own type for the bulk per-viewer packet sends. */
    private final @NotNull ReplayActorNPCImp npc;

    /** Last drawing state sent, so the per-tick drive only pays for changes. */
    private boolean drawingWeapon;

    public ReplayActorImp(
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull ReplayActorTrack track,
            @NotNull HomelandSecurity plugin
    ) {
        // The body has to exist before the base constructor runs, and it is needed here after it -
        // hence the hop through a private constructor rather than building it twice.
        this(new ReplayActorNPCImp(playerSnapshot, plugin), playerSnapshot, track, plugin);
    }

    private ReplayActorImp(
            @NotNull ReplayActorNPCImp npc,
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull ReplayActorTrack track,
            @NotNull HomelandSecurity plugin
    ) {
        super(npc, track, plugin, COMPONENT_KEY, displayNameTextOf(playerSnapshot, track, plugin));
        this.npc = npc;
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
            @NotNull HomelandSecurity plugin
    ) {
        Player portrayedPlayer = plugin.getServer().getPlayer(track.getActorUniqueIdentifier());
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
        npc.setCurrentLocation(placement);
        npc.spawn(viewer);
        npc.setEquipment(viewer, Map.of(EquipmentSlot.MAIN_HAND, packetItem(pose.getHeldItemBytes())));
    }

    @Override
    protected void renderTeleport(@NotNull Collection<Player> viewers, @NotNull Location destination) {
        npc.teleportAll(viewers, destination);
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
        npc.moveRelativeAll(viewers, deltaX, deltaY, deltaZ,
                destination.getYaw(), destination.getPitch());
    }

    @Override
    protected void renderRotation(@NotNull Collection<Player> viewers, float yawDegrees, float pitchDegrees) {
        npc.setRotationAll(viewers, yawDegrees, pitchDegrees);
    }

    @Override
    protected void renderHeldItem(@NotNull Collection<Player> viewers, byte @NotNull [] heldItemBytes) {
        npc.setEquipmentAll(viewers, Map.of(EquipmentSlot.MAIN_HAND, packetItem(heldItemBytes)));
    }

    @Override
    public void setDrawingWeapon(@NotNull Collection<Player> viewers, boolean drawing) {
        if (this.drawingWeapon == drawing) {
            return;
        }
        this.drawingWeapon = drawing;
        npc.setDrawingWeaponAll(viewers, drawing);
    }

    @Override
    public void playEffect(
            @NotNull Collection<Player> viewers,
            @NotNull ReplayKeyframeEffect effect,
            @Nullable ReplayProjectileShot projectileShot
    ) {
        // Facing is not sent here: the render tick applies the authored facing (through the
        // apply() call that precedes effect firing) before any effect goes out, so a swing or a
        // launch is already aimed at its target when its animation packet arrives.
        switch (effect) {
            case SWING -> npc.swingMainArmAll(viewers);
            case HURT -> npc.playDamageFlashAll(viewers);
            case PROJECTILE_LAUNCH -> launchProjectile(viewers, projectileShot);
            case DEATH -> settleIntoCorpsePose(viewers);
        }
    }

    /**
     * The fallen pose; the murder replay usually swaps the actor for the corpse instead. The body
     * is dropped onto whatever ground is below it first - a floating corpse reads as a rendering
     * bug, not a death.
     */
    private void settleIntoCorpsePose(@NotNull Collection<Player> viewers) {
        settleOntoGround(viewers);
        for (Player viewer : viewers) {
            npc.setPose(viewer, EntityPose.SLEEPING);
        }
    }

    /**
     * Spawns a short-lived packet projectile flying from the actor's eyes to the recorded target,
     * destroyed again once its recorded flight time is up.
     */
    private void launchProjectile(@NotNull Collection<Player> viewers, @Nullable ReplayProjectileShot projectileShot) {
        if (projectileShot == null || viewers.isEmpty()) {
            return;
        }

        Location launch = getCurrentLocation().add(0.0D, physicsConfig.get().eyeHeightBlocks(), 0.0D);
        double deltaX = projectileShot.getTargetX() - launch.getX();
        double deltaY = projectileShot.getTargetY() - launch.getY();
        double deltaZ = projectileShot.getTargetZ() - launch.getZ();
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        if (distance < 1.0E-3) {
            return;
        }

        if (projectileShot.isFirearm()) {
            drawTracer(viewers, launch, deltaX / distance, deltaY / distance, deltaZ / distance, distance);
            return;
        }

        int flightTicks = Math.max(1, projectileShot.getFlightTicks());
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
        EntityType projectileEntityType = projectileTypeOf(projectileShot.getProjectileBytes());

        PacketEventsAPI<?> packetEvents = plugin.getPacketEventsAPI();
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
        ReplayConfig config = plugin.getReplayConfig();
        PacketEventsAPI<?> packetEvents = plugin.getPacketEventsAPI();

        ParticleType<?> flash = particleNamed(config.getFirearmMuzzleFlashParticle());
        if (flash != null) {
            PacketFanout.send(packetEvents, viewers, PacketNPCFactory.createParticlePacket(
                    flash, muzzle.getX() + directionX * 0.5D, muzzle.getY() + directionY * 0.5D, muzzle.getZ() + directionZ * 0.5D));
        }

        ParticleType<?> tracer = particleNamed(config.getFirearmTracerParticle());
        if (tracer == null) {
            return;
        }
        double spacing = config.firearmTracerSpacingBlocks();
        for (double along = spacing; along < distance; along += spacing) {
            PacketFanout.send(packetEvents, viewers, PacketNPCFactory.createParticlePacket(
                    tracer, muzzle.getX() + directionX * along, muzzle.getY() + directionY * along, muzzle.getZ() + directionZ * along));
        }
    }

    /** A particle by its Minecraft name, or null for blank or unknown - a misspelt name draws nothing rather than something else. */
    private static @Nullable ParticleType<?> particleNamed(@NotNull String name) {
        if (name.isBlank()) {
            return null;
        }
        return ParticleTypes.getByName(name.contains(":") ? name : "minecraft:" + name);
    }

    /**
     * The packet entity a recorded projectile item renders as. Arrows and anything unrecognisable
     * fly as arrows - the honest default for a reconstructed shot.
     */
    private static @NotNull EntityType projectileTypeOf(byte @NotNull [] projectileBytes) {
        Material material = bukkitItem(projectileBytes).getType();
        return switch (material) {
            case SNOWBALL -> EntityTypes.SNOWBALL;
            case EGG -> EntityTypes.EGG;
            case ENDER_PEARL -> EntityTypes.ENDER_PEARL;
            case TRIDENT -> EntityTypes.TRIDENT;
            case SPECTRAL_ARROW -> EntityTypes.SPECTRAL_ARROW;
            default -> EntityTypes.ARROW;
        };
    }

    /**
     * Deserializes a stored item the same forgiving way {@code WeaponAttackDto} does: empty bytes
     * are an empty hand, and bytes from a version this server cannot read fall back to air rather
     * than fail the frame.
     */
    private static @NotNull org.bukkit.inventory.ItemStack bukkitItem(byte @NotNull [] itemBytes) {
        if (itemBytes.length == 0) {
            return new org.bukkit.inventory.ItemStack(Material.AIR);
        }
        try {
            return org.bukkit.inventory.ItemStack.deserializeBytes(itemBytes);
        } catch (IllegalArgumentException | IllegalStateException unreadableItem) {
            return new org.bukkit.inventory.ItemStack(Material.AIR);
        }
    }

    private static @NotNull ItemStack packetItem(byte @NotNull [] itemBytes) {
        return SpigotConversionUtil.fromBukkitItemStack(bukkitItem(itemBytes));
    }
}
