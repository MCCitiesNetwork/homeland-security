package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerToolAffectedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.PlayerToolEffectRemovedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.HandCuffs;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ItemToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.OfficerTool;
import com.minecraftcitiesnetwork.homelandsecurity.tool.PlayerForgetting;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Main thread only: the follow tasks and the cooldowns are plain maps, and the registry answers on the
 * thread that asks.
 */
public class HandCuffsImp extends ItemToolImp<HandCuffsConfig, PlayerInteractAtEntityEvent> implements HandCuffs, PlayerForgetting, OfficerTool {

    /**
     * Active follow tasks by cuffed player. Static because tool instances are rebuilt on every
     * reload and the running task must stay reachable across them.
     */
    private static final @NotNull Map<UUID, HandcuffTask> activeTasks = new HashMap<>();

    private final @NotNull Map<UUID, Long> actionCooldowns = new HashMap<>();
    private static final long ACTION_COOLDOWN_MILLIS = 500L;

    /**
     * Whether this player is cuffed right now, answered off the follow-task map, which holds the
     * leash itself.
     */
    public static boolean isCuffedNow(@NotNull UUID playerUniqueIdentifier) {
        return activeTasks.containsKey(playerUniqueIdentifier);
    }

    /**
     * The officer holding this player's cuffs, while both the cuff and the officer last.
     */
    public static @NotNull Optional<Player> getCuffingOfficer(@NotNull UUID cuffedUniqueIdentifier) {
        HandcuffTask task = activeTasks.get(cuffedUniqueIdentifier);
        return Optional.ofNullable(task != null ? task.actorPlayer : null);
    }

    /**
     * The player this officer holds in handcuffs, if any. When they hold several, one of them.
     */
    public static @NotNull Optional<Player> findCuffedBy(@NotNull UUID officerUniqueIdentifier) {
        for (HandcuffTask task : activeTasks.values()) {
            if (task.actorPlayer.getUniqueId().equals(officerUniqueIdentifier)) {
                return Optional.of(task.targetPlayer);
            }
        }
        return Optional.empty();
    }

    /**
     * Kills the physical leash right now, with no sounds, messages or registry work. Jailing calls
     * it before the teleport, whether or not the registry still held the cuffs effect: a
     * still-ticking leash would snap the delivered prisoner back out of the jail.
     */
    public static void releaseLeash(@NotNull UUID cuffedUniqueIdentifier) {
        HandcuffTask task = activeTasks.remove(cuffedUniqueIdentifier);
        if (task != null) {
            task.cancel();
        }
    }

    public HandCuffsImp(@NotNull ToolHost plugin) {
        super(
                plugin.handCuffsConfig(),
                plugin.handCuffsConfig().itemStack(),
                PlayerInteractAtEntityEvent.class,
                plugin
        );
    }

    public void cuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        long duration = effectDurationMillis();
        Messages.send(actorPlayer, MessageKeys.JAIL_CUFFED, Messages.value("player", targetPlayer.getName()),
                Messages.value("seconds", String.valueOf(duration / 1000)));

        config.cuffSound().ifPresent(cuffSound -> {
            var sound = Sound.sound(cuffSound,
                    Sound.Source.PLAYER, config.cuffSoundVolume(), config.cuffSoundPitch());
            actorPlayer.playSound(sound);
            targetPlayer.playSound(sound);
        });
        plugin.toolRegistry().putEffect(targetPlayer.getUniqueId(), this, duration);
        new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, duration).callEvent();
    }

    @Override
    public void forget(@NotNull UUID playerUniqueIdentifier) {
        actionCooldowns.remove(playerUniqueIdentifier);
    }

    public void uncuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        // Cancel and remove the specific task for this target
        HandcuffTask task = activeTasks.remove(targetPlayer.getUniqueId());
        if (task != null) {
            task.cancel();
        }

        Messages.send(actorPlayer, MessageKeys.JAIL_UNCUFFED, Messages.value("player", targetPlayer.getName()));
        // The prisoner is told as well, as they are when the cuffs run out: only their bar was cleared.
        if (targetPlayer.isOnline()) {
            Messages.send(targetPlayer, MessageKeys.JAIL_NO_LONGER_CUFFED);
        }
        playUncuffFeedback(actorPlayer, targetPlayer);

        plugin.toolRegistry().removeEffect(targetPlayer.getUniqueId(), this);
        new PlayerToolEffectRemovedEvent(
                        targetPlayer,
                        this,
                        PlayerToolEffectRemovedEvent.RemovalReason.MANUAL_REMOVAL,
                        actorPlayer
                ).callEvent();
    }

    /**
     * The cuffed player broke out themselves: same cleanup as an uncuff, but the removal reason
     * says ESCAPED and no officer is credited - the whole point is that nobody released them.
     * Messaging stays with the caller, which knows the roll that got them here.
     *
     * @param escapee the player who rolled their way out
     */
    public void escapeCuffs(@NotNull Player escapee) {
        HandcuffTask task = activeTasks.remove(escapee.getUniqueId());
        if (task != null) {
            task.cancel();
        }

        playUncuffFeedback(escapee);

        plugin.toolRegistry().removeEffect(escapee.getUniqueId(), this);
        new PlayerToolEffectRemovedEvent(
                        escapee,
                        this,
                        PlayerToolEffectRemovedEvent.RemovalReason.ESCAPED
                ).callEvent();
    }

    /**
     * The release feedback: the uncuff sound to whoever is around to hear it, and the cuffed
     * action bar cleared instead of lingering until it fades.
     */
    private void playUncuffFeedback(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        uncuffSound().ifPresent(sound -> {
            if (actorPlayer.isOnline()) {
                actorPlayer.playSound(sound);
            }
            if (targetPlayer.isOnline()) {
                targetPlayer.playSound(sound);
            }
        });
        clearCuffedBar(targetPlayer);
    }

    /** The release feedback when no officer let them go: the sound for the player alone, and the bar cleared. */
    private void playUncuffFeedback(@NotNull Player targetPlayer) {
        uncuffSound().ifPresent(sound -> {
            if (targetPlayer.isOnline()) {
                targetPlayer.playSound(sound);
            }
        });
        clearCuffedBar(targetPlayer);
    }

    private @NotNull Optional<Sound> uncuffSound() {
        return config.uncuffSound()
                .map(uncuffSound -> Sound.sound(uncuffSound, Sound.Source.PLAYER, config.uncuffSoundVolume(), config.uncuffSoundPitch()));
    }

    private static void clearCuffedBar(@NotNull Player targetPlayer) {
        if (targetPlayer.isOnline()) {
            targetPlayer.sendActionBar(Component.empty());
        }
    }

    /**
     * Stops the physical follow task when the registry removes the effect (jailing, manual
     * removal by class). Without this the registry entry disappears while the task keeps dragging
     * the target — e.g. a freshly jailed prisoner pulled across the map toward the officer.
     * No registry calls happen here, so there is no removal loop.
     * <p>
     * The bar goes with the task. An uncuff clears it through {@link #playUncuffFeedback}, but
     * being jailed removes the effect through the registry instead and never reaches that: the
     * prisoner arrived in their cell still watching an officer and a countdown that had ended.
     */
    @Override
    public void onEffectRemoved(@NotNull UUID playerUniqueIdentifier) {
        HandcuffTask task = activeTasks.remove(playerUniqueIdentifier);
        if (task != null) {
            task.cancel();
        }

        Player targetPlayer = plugin.plugin().getServer().getPlayer(playerUniqueIdentifier);
        if (targetPlayer != null && targetPlayer.isOnline()) {
            targetPlayer.sendActionBar(Component.empty());
        }
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player targetPlayer)) {
            return;
        }

        // Prevent double triggers when Bukkit fires the event twice for one click
        long now = System.currentTimeMillis();
        if (now - actionCooldowns.getOrDefault(actorPlayer.getUniqueId(), 0L) < ACTION_COOLDOWN_MILLIS) {
            return;
        }
        actionCooldowns.put(actorPlayer.getUniqueId(), now);

        if (plugin.toolRegistry().isPlayerUnderEffect(targetPlayer.getUniqueId(), HandCuffs.class)) {
            // Cuffs on, cuffs off - one gesture, no modifier.
            uncuffPlayer(actorPlayer, targetPlayer);
            return;
        }
        cuffPlayer(actorPlayer, targetPlayer);

        // Prevent creating multiple tasks if somehow triggered again
        if (!activeTasks.containsKey(targetPlayer.getUniqueId())) {
            HandcuffTask newTask = new HandcuffTask(actorPlayer, targetPlayer, this);
            activeTasks.put(targetPlayer.getUniqueId(), newTask);
            newTask.runTaskTimer(plugin.plugin(), 0L, config.pullTaskPeriodTicks());
        }
    }

    @Override
    public @NotNull String noPermissionKey() {
        return MessageKeys.TOOL_CUFFS_NO_PERMISSION_LINE;
    }

    /** The officer holding this prisoner may let them go whatever happened to their node since. */
    @Override
    public boolean mayUseWithoutNode(@NotNull Player actor, @NotNull Event event) {
        return event instanceof PlayerInteractAtEntityEvent atEntity
                && atEntity.getRightClicked() instanceof Player target
                && getCuffingOfficer(target.getUniqueId())
                        .filter(officer -> officer.getUniqueId().equals(actor.getUniqueId()))
                        .isPresent();
    }

    @Override
    public long effectDurationMillis() {
        return (long) config.effectDurationMillis();
    }

    @Override
    public @NotNull Optional<BukkitRunnable> runnable() {
        // no single runnable since we manage multiple
        return Optional.empty();
    }

    public @NotNull Optional<BukkitRunnable> getRunnable(@NotNull UUID targetId) {
        return Optional.ofNullable(activeTasks.get(targetId));
    }

    public @NotNull HandCuffsConfig handCuffsConfig() {
        return config;
    }

    /**
     * The leash, in three zones from the officer: slack (free movement), elastic (a spring added
     * onto the player's own velocity, so they can still steer), taut (the pull owns the motion).
     * Two failsafes snap the player to the officer: too far, or stuck taut without moving.
     */
    private static class HandcuffTask extends BukkitRunnable {
        /** Vanilla jump velocity, the hop the step assist gives over full blocks. */
        private static final double STEP_ASSIST_JUMP_VELOCITY = 0.42;

        private final @NotNull Player actorPlayer;
        private final @NotNull Player targetPlayer;
        private final @NotNull HandCuffsImp handCuffsImp;

        private final long startTime;
        private final int periodTicks;

        private long runsAlive;
        private int stuckRuns;
        private @Nullable Location lastPosition;

        public HandcuffTask(
                @NotNull Player officer,
                @NotNull Player targetPlayer,
                @NotNull HandCuffsImp handCuffsImp
        ) {
            this.actorPlayer = officer;
            this.targetPlayer = targetPlayer;
            this.handCuffsImp = handCuffsImp;
            this.startTime = System.currentTimeMillis();
            this.periodTicks = handCuffsImp.handCuffsConfig().pullTaskPeriodTicks();
        }

        @Override
        public void run() {
            if(startTime + handCuffsImp.effectDurationMillis() < System.currentTimeMillis()) {
                expire();
                Messages.send(targetPlayer, MessageKeys.JAIL_NO_LONGER_CUFFED);
                return; // a canceled task must not apply one more pull below
            }
            if (!actorPlayer.isOnline() || !targetPlayer.isOnline() || actorPlayer.getWorld() != targetPlayer.getWorld()) {
                // Only the physics stop here. A cuffed player who disconnects is handled by the
                // custody-disconnect listener, which captured the cuff at quit time and prompts
                // the custodian to sentence them in absentia.
                stopTask();
                return;
            }

            runsAlive++;
            var config = handCuffsImp.handCuffsConfig();

            // Anchored to the officer's position, not their gaze: turning the head must not whip.
            Location officerLocation = Positions.of(actorPlayer);
            Location cuffedLocation = Positions.of(targetPlayer);
            Vector toOfficer = officerLocation.toVector().subtract(cuffedLocation.toVector());
            double distance = toOfficer.length();

            if (distance > config.teleportDistance()) {
                snapToOfficer(officerLocation);
            } else if (distance > config.slackDistance()) {
                pull(config, officerLocation, cuffedLocation, toOfficer, distance);
            } else {
                stuckRuns = 0; // inside the slack: free movement, nothing to track
            }

            renderFeedback(config, officerLocation, cuffedLocation);
        }

        private void pull(
                @NotNull HandCuffsConfig config,
                @NotNull Location officerLocation,
                @NotNull Location cuffedLocation,
                @NotNull Vector toOfficer,
                double distance
        ) {
            // Full 3D: a rope pulls along itself, so an officer above pulls the player up too.
            Vector direction = toOfficer.clone().normalize();

            boolean taut = distance >= config.tautDistance();
            Vector velocity = targetPlayer.getVelocity();

            if (taut) {
                // The leash owns the motion; downward stays with gravity, upward is the leash's job.
                velocity.setX(direction.getX() * config.maxPullSpeed());
                velocity.setZ(direction.getZ() * config.maxPullSpeed());
                if (direction.getY() > 0) {
                    velocity.setY(Math.max(velocity.getY(), direction.getY() * config.maxPullSpeed()));
                }
            } else {
                // Elastic: added onto the player's own velocity so their steering survives.
                double excess = distance - config.slackDistance();
                velocity.add(direction.clone().multiply(config.springStrength() * excess));

                double horizontalSpeed = Math.hypot(velocity.getX(), velocity.getZ());
                if (horizontalSpeed > config.maxPullSpeed()) {
                    double scale = config.maxPullSpeed() / horizontalSpeed;
                    velocity.setX(velocity.getX() * scale);
                    velocity.setZ(velocity.getZ() * scale);
                }
                // Upward capped so the spring cannot launch; downward is just falling, never capped.
                if (velocity.getY() > config.maxPullSpeed()) {
                    velocity.setY(config.maxPullSpeed());
                }
            }

            // Step assist: a full block ahead with headroom gets the vanilla jump that being
            // dragged denies you. Fences and walls stay blocking; the stuck failsafe covers those.
            if (config.isStepAssistEnabled() && isServerSideOnGround(targetPlayer)) {
                Location ahead = cuffedLocation.clone().add(direction.getX() * 0.8, 0, direction.getZ() * 0.8);
                boolean blockedAtFeet = !ahead.getBlock().isPassable();
                boolean headroom = ahead.clone().add(0, 1, 0).getBlock().isPassable()
                        && cuffedLocation.clone().add(0, 2, 0).getBlock().isPassable();
                if (blockedAtFeet && headroom) {
                    velocity.setY(STEP_ASSIST_JUMP_VELOCITY);
                }
            }

            targetPlayer.setVelocity(velocity);

            // Stuck taut against geometry the hop cannot solve: snap after the configured time.
            if (taut && lastPosition != null && lastPosition.getWorld() == cuffedLocation.getWorld()
                    && cuffedLocation.distanceSquared(lastPosition) < 0.01) {
                stuckRuns++;
                if ((long) stuckRuns * periodTicks >= config.stuckTicks()) {
                    snapToOfficer(officerLocation);
                }
            } else {
                stuckRuns = 0;
            }
            lastPosition = cuffedLocation;
        }

        public boolean isServerSideOnGround(@NotNull Entity entity) {
            BoundingBox box = entity.getBoundingBox().clone().expand(0, -0.1, 0, 0, 0, 0);
            World world = entity.getWorld();

            int minX = (int) Math.floor(box.getMinX());
            int minY = (int) Math.floor(box.getMinY());
            int minZ = (int) Math.floor(box.getMinZ());
            int maxX = (int) Math.floor(box.getMaxX());
            int maxZ = (int) Math.floor(box.getMaxZ());

            return IntStream.rangeClosed(minX, maxX).anyMatch(x -> IntStream.rangeClosed(minZ, maxZ)
                    .anyMatch(z -> !world.getBlockAt(x, minY, z).isPassable()));
        }

        /**
         * Teleports the cuffed player just behind the officer, falling back to the officer's own
         * spot when behind is inside a block.
         */
        private void snapToOfficer(@NotNull Location officerLocation) {
            // A serving prisoner is never snapped out of their jail: the leash breaks at the door
            // instead. Only fires with the prisoner inside and the officer outside, so dragging a
            // fugitive back toward a jail keeps working.
            var jailingManager = handCuffsImp.plugin.jailingManager();
            if (jailingManager.getRemainingSentenceMs(targetPlayer.getUniqueId()).orElse(0L) > 0
                    && jailingManager.isInJailRegion(targetPlayer)
                    && !jailingManager.isInJailRegion(actorPlayer)) {
                stopTask();
                return;
            }

            stuckRuns = 0;

            Location flatFacing = officerLocation.clone();
            flatFacing.setPitch(0);
            Location behind = officerLocation.clone().subtract(flatFacing.getDirection().multiply(1.2));

            boolean behindIsFree = behind.getBlock().isPassable() && behind.clone().add(0, 1, 0).getBlock().isPassable();
            // Through the pass: the restraint guard would refuse a bare teleport of a cuffed player.
            PluginTeleport.perform(targetPlayer, behindIsFree ? behind : officerLocation);
        }

        /**
         * Zone-independent feedback: leash particles, cuffed action bar, slowness.
         */
        private void renderFeedback(
                @NotNull HandCuffsConfig config,
                @NotNull Location officerLocation,
                @NotNull Location cuffedLocation
        ) {
            long ticksAlive = runsAlive * periodTicks;

            if (ticksAlive % Math.max(periodTicks, config.particlePeriodTicks()) < periodTicks) {
                drawLeashLine(config, officerLocation, cuffedLocation);
            }

            // Once a second: the bar out-lives its resend window, and the slowness its duration.
            if (ticksAlive % 20 < periodTicks) {
                int amplifier = config.slownessAmplifier();
                if (amplifier >= 0) {
                    targetPlayer.addPotionEffect(new PotionEffect(
                            PotionEffectType.SLOWNESS, 60, amplifier, true, false, false));
                }

                long remainingMs = Math.max(0, startTime + handCuffsImp.effectDurationMillis() - System.currentTimeMillis());
                config.getCuffedActionBar(Map.of(
                        "%officer_name%", actorPlayer.getName(),
                        "%remaining_time%", DurationUtil.format(remainingMs))).ifPresent(targetPlayer::sendActionBar);
            }
        }

        private void drawLeashLine(
                @NotNull HandCuffsConfig config,
                @NotNull Location officerLocation,
                @NotNull Location cuffedLocation
        ) {
            Optional<Particle> leash = config.leashParticle();
            if (leash.isEmpty()) {
                return;
            }
            Particle particle = leash.orElseThrow();

            Location from = officerLocation.clone().add(0, 1.0, 0);
            Location to = cuffedLocation.clone().add(0, 1.0, 0);
            Vector line = to.toVector().subtract(from.toVector());
            double length = line.length();
            if (length < 0.5 || length > 24) {
                return;
            }

            Vector stepVector = line.normalize().multiply(0.5);
            Location point = from.clone();
            for (double travelled = 0; travelled < length; travelled += 0.5) {
                from.getWorld().spawnParticle(particle, point, 1, 0, 0, 0, 0);
                point.add(stepVector);
            }
        }

        private void stopTask() {
            this.cancel();
            activeTasks.remove(targetPlayer.getUniqueId());
            handCuffsImp.uncuffPlayer(actorPlayer, targetPlayer);
        }

        /**
         * Natural expiry: unlike {@link #stopTask()}, this does not message the actor with
         * "Uncuffed:" nor fire MANUAL_REMOVAL - the effect ran out on its own.
         */
        private void expire() {
            this.cancel();
            activeTasks.remove(targetPlayer.getUniqueId());
            handCuffsImp.playUncuffFeedback(targetPlayer);
            var plugin = handCuffsImp.plugin;
            plugin.toolRegistry().removeEffect(targetPlayer.getUniqueId(), handCuffsImp);
            new PlayerToolEffectRemovedEvent(
                            targetPlayer,
                            handCuffsImp,
                            PlayerToolEffectRemovedEvent.RemovalReason.EXPIRED
                    ).callEvent();
        }
    }
}