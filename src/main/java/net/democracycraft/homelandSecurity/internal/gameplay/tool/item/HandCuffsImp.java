package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import com.google.common.base.Optional;
import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolAffectedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolEffectRemovedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.HandCuffs;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.ProcessingRoomListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HandCuffsImp extends ItemToolImp<HandCuffsConfig, PlayerInteractAtEntityEvent> implements HandCuffs {

    /**
     * Active follow tasks by cuffed player. Static because tool instances are rebuilt on every
     * reload and the running task must stay reachable across them.
     */
    private static final Map<UUID, HandcuffTask> activeTasks = new ConcurrentHashMap<>();

    private final Map<UUID, Long> actionCooldowns = new ConcurrentHashMap<>();
    private static final long ACTION_COOLDOWN_MILLIS = 500L;

    /**
     * Whether this player is cuffed right now, answered synchronously off the follow-task map -
     * the registry's effect lookup is async and event handlers cannot wait for it.
     */
    public static boolean isCuffedNow(@NotNull UUID playerUniqueIdentifier) {
        return activeTasks.containsKey(playerUniqueIdentifier);
    }

    /**
     * The officer holding this player's cuffs, while both the cuff and the officer last.
     */
    public static java.util.Optional<Player> getCuffingOfficer(@NotNull UUID cuffedUniqueIdentifier) {
        HandcuffTask task = activeTasks.get(cuffedUniqueIdentifier);
        return java.util.Optional.ofNullable(task != null ? task.actorPlayer : null);
    }

    /**
     * Kills the physical leash right now, synchronously - no sounds, messages or registry work.
     * For flows that must not race the drag (jailing removes the effect asynchronously, and a
     * still-ticking leash would snap the delivered prisoner back out of the jail).
     */
    public static void releaseLeash(@NotNull UUID cuffedUniqueIdentifier) {
        HandcuffTask task = activeTasks.remove(cuffedUniqueIdentifier);
        if (task != null) {
            task.cancel();
        }
    }

    public HandCuffsImp(@NotNull HomelandSecurity plugin) {
        super(
                plugin.getHandCuffsConfig(),
                plugin.getHandCuffsConfig().getItemStack(),
                PlayerInteractAtEntityEvent.class,
                plugin
        );
    }

    public void cuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        long duration = getEffectDurationMillis();
        actorPlayer.sendMessage(Component.text("Cuffed: " + targetPlayer.getName() + " for " + duration / 1000 + " seconds."));

        var cuffSound = config.getCuffSound();
        if (cuffSound != null) {
            var sound = Sound.sound(cuffSound,
                    Sound.Source.PLAYER, config.getCuffSoundVolume(), config.getCuffSoundPitch());
            actorPlayer.playSound(sound);
            targetPlayer.playSound(sound);
        }
        // The registry future completes off-main; the sync event must fire on the main thread.
        plugin.getToolRegistry().putEffect(targetPlayer.getUniqueId(), this, duration)
                .thenAccept(ignored -> plugin.getServer().getScheduler().runTask(plugin, () ->
                        new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, duration).callEvent()))
                .exceptionally(ex -> {
                    plugin.getComponentLogger().warn(Component.text(
                            "[Tools] Failed to register cuff effect for " + targetPlayer.getName() + ": " + ex.getMessage(),
                            NamedTextColor.RED));
                    return null;
                });
    }

    public void uncuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        // Cancel and remove the specific task for this target
        HandcuffTask task = activeTasks.remove(targetPlayer.getUniqueId());
        if (task != null) {
            task.cancel();
        }

        actorPlayer.sendMessage(Component.text("Uncuffed: " + targetPlayer.getName()));
        playUncuffFeedback(actorPlayer, targetPlayer);

        // The registry future completes off-main; the sync event must fire on the main thread.
        plugin.getToolRegistry().removeEffect(targetPlayer.getUniqueId(), this)
                .thenAccept(ignored -> Bukkit.getScheduler().runTask(plugin, () ->
                        new PlayerToolEffectRemovedEvent(
                                targetPlayer,
                                this,
                                PlayerToolEffectRemovedEvent.RemovalReason.MANUAL_REMOVAL,
                                actorPlayer
                        ).callEvent()))
                .exceptionally(ex -> {
                    plugin.getComponentLogger().warn(Component.text(
                            "[Tools] Failed to remove cuff effect for " + targetPlayer.getName() + ": " + ex.getMessage(),
                            NamedTextColor.RED));
                    return null;
                });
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

        playUncuffFeedback(null, escapee);

        plugin.getToolRegistry().removeEffect(escapee.getUniqueId(), this)
                .thenAccept(ignored -> Bukkit.getScheduler().runTask(plugin, () ->
                        new PlayerToolEffectRemovedEvent(
                                escapee,
                                this,
                                PlayerToolEffectRemovedEvent.RemovalReason.ESCAPED,
                                null
                        ).callEvent()))
                .exceptionally(ex -> {
                    plugin.getComponentLogger().warn(Component.text(
                            "[Tools] Failed to remove escaped cuff effect for " + escapee.getName() + ": " + ex.getMessage(),
                            NamedTextColor.RED));
                    return null;
                });
    }

    /**
     * The release feedback: the uncuff sound to whoever is around to hear it, and the cuffed
     * action bar cleared instead of lingering until it fades.
     */
    private void playUncuffFeedback(@org.jetbrains.annotations.Nullable Player actorPlayer, @NotNull Player targetPlayer) {
        var uncuffSound = config.getUncuffSound();
        if (uncuffSound != null) {
            var sound = Sound.sound(uncuffSound,
                    Sound.Source.PLAYER, config.getUncuffSoundVolume(), config.getUncuffSoundPitch());
            if (actorPlayer != null && actorPlayer.isOnline()) {
                actorPlayer.playSound(sound);
            }
            if (targetPlayer.isOnline()) {
                targetPlayer.playSound(sound);
            }
        }
        if (targetPlayer.isOnline()) {
            targetPlayer.sendActionBar(Component.empty());
        }
    }

    /**
     * Stops the physical follow task when the registry removes the effect (jailing, manual
     * removal by class). Without this the registry entry disappears while the task keeps dragging
     * the target — e.g. a freshly jailed prisoner pulled across the map toward the officer.
     * No registry calls happen here, so there is no removal loop.
     */
    @Override
    public void onEffectRemoved(@NotNull UUID playerUniqueIdentifier) {
        HandcuffTask task = activeTasks.remove(playerUniqueIdentifier);
        if (task != null) {
            task.cancel();
        }
    }

    @Override
    public void activate(@NotNull Player actorPlayer, @NotNull PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player targetPlayer)) {
            return;
        }

        // Prevent double triggers due to async delay or Bukkit firing events too fast
        long now = System.currentTimeMillis();
        if (now - actionCooldowns.getOrDefault(actorPlayer.getUniqueId(), 0L) < ACTION_COOLDOWN_MILLIS) {
            return;
        }
        actionCooldowns.put(actorPlayer.getUniqueId(), now);

        plugin.getToolRegistry().isPlayerUnderEffect(
                targetPlayer.getUniqueId(),
                HandCuffs.class
        ).thenAccept(underEffect -> {
            if (underEffect) {
                // Player is already cuffed
                if (actorPlayer.isSneaking()) {
                    // Officer sneaking: Remove cuffs
                    uncuffPlayer(actorPlayer, targetPlayer);
                } else {
                    // Officer standing: Open jail menu
                    checkForJailing(actorPlayer, targetPlayer);
                }
            } else {
                // Player is not cuffed
                cuffPlayer(actorPlayer, targetPlayer);

                // Run task on main thread to avoid async issues with BukkitRunnable
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    // Prevent creating multiple tasks if somehow triggered again
                    if (!activeTasks.containsKey(targetPlayer.getUniqueId())) {
                        HandcuffTask newTask = new HandcuffTask(actorPlayer, targetPlayer, this);
                        activeTasks.put(targetPlayer.getUniqueId(), newTask);
                        newTask.runTaskTimer(plugin, 0L, config.getPullTaskPeriodTicks());
                    }
                });
            }
        });
    }

    private void checkForJailing(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (HomelandSecurityPermission.JAIL_PLAYER.has(actorPlayer)) { // check if player has permission to jail
                plugin.getPlayerRecordManager()
                        .getOrCreateCriminalRecord(targetPlayer.getUniqueId())
                        .thenAccept(record -> {
                            if (record.getWantedLevel() > 0) {
                                plugin.getServer().getScheduler().runTask(plugin, () -> {
                                    if (isAlreadyJailedNonFugitive(targetPlayer)) {
                                        plugin.getJailNotificationService().notifyAlreadyJailed(actorPlayer, targetPlayer.getName());
                                        return;
                                    }
                                    processingCycle(actorPlayer, targetPlayer);
                                });
                            }
                        });
            }
        });
    }

    /**
     * A target already serving a sentence may only be processed again as a fugitive (recapture).
     */
    private boolean isAlreadyJailedNonFugitive(@NotNull Player targetPlayer) {
        try {
            var jailingManager = plugin.getJailingManager();
            return jailingManager.getRemainingSentenceMs(targetPlayer.getUniqueId()).orElse(0L) > 0L
                    && !jailingManager.getFugitiveManager().isFugitive(targetPlayer);
        } catch (IllegalStateException notReady) {
            return false;
        }
    }

    private void processingCycle(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.PROCESSING_ROOM));

        ProcessingRoomListMenuConfig config = new ProcessingRoomListMenuConfig(plugin.getJailMenuConfigProvider().getProcessingRoomListMenuConfig());

        // The list guides the officer: suspects are walked to the room now, so picking one starts
        // the compass action bar for whoever does the walking; distances sort by their position.
        ProcessingRoomListMenu menu = new ProcessingRoomListMenu(
                plugin,
                actorPlayer,
                jailRegions,
                config
        );

        Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            actorPlayer.showDialog(dialog);
        }
    }

    @Override
    public long getEffectDurationMillis() {
        return (long) config.getEffectDurationMillis();
    }

    @Override
    public Optional<BukkitRunnable> getRunnable() {
        // no single runnable since we manage multiple
        return Optional.absent();
    }

    public @NotNull Optional<BukkitRunnable> getRunnable(@NotNull UUID targetId) {
        return Optional.fromNullable(activeTasks.get(targetId));
    }

    public HandCuffsConfig getHandCuffsConfig() {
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

        private final Player actorPlayer;
        private final Player targetPlayer;
        private final HandCuffsImp handCuffsImp;

        private final long startTime;
        private final int periodTicks;

        private long runsAlive;
        private int stuckRuns;
        private Location lastPosition;

        public HandcuffTask(
                @NotNull Player officer,
                @NotNull Player targetPlayer,
                @NotNull HandCuffsImp handCuffsImp
        ) {
            this.actorPlayer = officer;
            this.targetPlayer = targetPlayer;
            this.handCuffsImp = handCuffsImp;
            this.startTime = System.currentTimeMillis();
            this.periodTicks = handCuffsImp.getHandCuffsConfig().getPullTaskPeriodTicks();
        }

        @Override
        public void run() {
            if(startTime + handCuffsImp.getEffectDurationMillis() < System.currentTimeMillis()) {
                expire();
                targetPlayer.sendMessage(Component.text("You are no longer handcuffed.", NamedTextColor.GREEN));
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
            var config = handCuffsImp.getHandCuffsConfig();

            // Anchored to the officer's position, not their gaze: turning the head must not whip.
            Location officerLocation = actorPlayer.getLocation();
            Location cuffedLocation = targetPlayer.getLocation();
            Vector toOfficer = officerLocation.toVector().subtract(cuffedLocation.toVector());
            double distance = toOfficer.length();

            if (distance > config.getTeleportDistance()) {
                snapToOfficer(officerLocation);
            } else if (distance > config.getSlackDistance()) {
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

            boolean taut = distance >= config.getTautDistance();
            Vector velocity = targetPlayer.getVelocity();

            if (taut) {
                // The leash owns the motion; downward stays with gravity, upward is the leash's job.
                velocity.setX(direction.getX() * config.getMaxPullSpeed());
                velocity.setZ(direction.getZ() * config.getMaxPullSpeed());
                if (direction.getY() > 0) {
                    velocity.setY(Math.max(velocity.getY(), direction.getY() * config.getMaxPullSpeed()));
                }
            } else {
                // Elastic: added onto the player's own velocity so their steering survives.
                double excess = distance - config.getSlackDistance();
                velocity.add(direction.clone().multiply(config.getSpringStrength() * excess));

                double horizontalSpeed = Math.hypot(velocity.getX(), velocity.getZ());
                if (horizontalSpeed > config.getMaxPullSpeed()) {
                    double scale = config.getMaxPullSpeed() / horizontalSpeed;
                    velocity.setX(velocity.getX() * scale);
                    velocity.setZ(velocity.getZ() * scale);
                }
                // Upward capped so the spring cannot launch; downward is just falling, never capped.
                if (velocity.getY() > config.getMaxPullSpeed()) {
                    velocity.setY(config.getMaxPullSpeed());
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
                if ((long) stuckRuns * periodTicks >= config.getStuckTicks()) {
                    snapToOfficer(officerLocation);
                }
            } else {
                stuckRuns = 0;
            }
            lastPosition = cuffedLocation;
        }

        public boolean isServerSideOnGround(Entity entity) {
            BoundingBox box = entity.getBoundingBox().clone().expand(0, -0.1, 0, 0, 0, 0);
            World world = entity.getWorld();

            int minX = (int) Math.floor(box.getMinX());
            int minY = (int) Math.floor(box.getMinY());
            int minZ = (int) Math.floor(box.getMinZ());
            int maxX = (int) Math.floor(box.getMaxX());
            int maxZ = (int) Math.floor(box.getMaxZ());

            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block block = world.getBlockAt(x, minY, z);
                    if (!block.isPassable()) {
                        return true;
                    }
                }
            }
            return false;
        }

        /**
         * Teleports the cuffed player just behind the officer, falling back to the officer's own
         * spot when behind is inside a block.
         */
        private void snapToOfficer(@NotNull Location officerLocation) {
            // A serving prisoner is never snapped out of their jail: the leash breaks at the door
            // instead. Only fires with the prisoner inside and the officer outside, so dragging a
            // fugitive back toward a jail keeps working.
            var jailingManager = handCuffsImp.plugin.getJailingManager();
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

            if (ticksAlive % Math.max(periodTicks, config.getParticlePeriodTicks()) < periodTicks) {
                drawLeashLine(config, officerLocation, cuffedLocation);
            }

            // Once a second: the bar out-lives its resend window, and the slowness its duration.
            if (ticksAlive % 20 < periodTicks) {
                int amplifier = config.getSlownessAmplifier();
                if (amplifier >= 0) {
                    targetPlayer.addPotionEffect(new PotionEffect(
                            PotionEffectType.SLOWNESS, 60, amplifier, true, false, false));
                }

                long remainingMs = Math.max(0, startTime + handCuffsImp.getEffectDurationMillis() - System.currentTimeMillis());
                Component bar = config.getCuffedActionBar(Map.of(
                        "%officer_name%", actorPlayer.getName(),
                        "%remaining_time%", DurationUtil.format(remainingMs)));
                if (bar != null) {
                    targetPlayer.sendActionBar(bar);
                }
            }
        }

        private void drawLeashLine(
                @NotNull HandCuffsConfig config,
                @NotNull Location officerLocation,
                @NotNull Location cuffedLocation
        ) {
            var particle = config.getLeashParticle();
            if (particle == null) {
                return;
            }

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
            handCuffsImp.playUncuffFeedback(null, targetPlayer);
            var plugin = handCuffsImp.plugin;
            plugin.getToolRegistry().removeEffect(targetPlayer.getUniqueId(), handCuffsImp)
                    .thenAccept(ignored -> Bukkit.getScheduler().runTask(plugin, () ->
                            new PlayerToolEffectRemovedEvent(
                                    targetPlayer,
                                    handCuffsImp,
                                    PlayerToolEffectRemovedEvent.RemovalReason.EXPIRED,
                                    null
                            ).callEvent()))
                    .exceptionally(ex -> {
                        plugin.getComponentLogger().warn(Component.text(
                                "[Tools] Failed to remove expired cuff effect for " + targetPlayer.getName() + ": " + ex.getMessage(),
                                NamedTextColor.RED));
                        return null;
                    });
        }
    }
}