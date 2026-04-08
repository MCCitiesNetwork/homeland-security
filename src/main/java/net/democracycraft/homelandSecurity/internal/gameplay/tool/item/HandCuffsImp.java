package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import com.google.common.base.Optional;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolAffectedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool.PlayerToolEffectRemovedEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.HandCuffs;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
import net.democracycraft.homelandSecurity.api.util.permission.CrimePermission;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailListMenu;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class HandCuffsImp extends ItemToolImp<HandCuffsConfig, PlayerInteractAtEntityEvent> implements HandCuffs {

    private final NamespacedKey handCuffedKey;

    private @Nullable HandcuffTask task = null;

    public HandCuffsImp(@NotNull HomelandSecurity plugin) {
        super(
                plugin.getHandCuffsConfig(),
                plugin.getHandCuffsConfig().getItemStack(),
                PlayerInteractAtEntityEvent.class,
                plugin
        );
        this.handCuffedKey = new NamespacedKey(config.getNamespace(), config.getKey());
    }

    public void cuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        AttributeInstance attributeInstance = targetPlayer.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attributeInstance != null) {
            attributeInstance.addModifier(new AttributeModifier(handCuffedKey, -1.0, AttributeModifier.Operation.ADD_SCALAR));
        }
        long duration = getEffectDurationMillis();
        plugin.getToolRegistry().putEffect(targetPlayer.getUniqueId(), this, duration).thenAccept(ignored -> {
            Bukkit.getPluginManager().callEvent(new PlayerToolAffectedEvent(actorPlayer, targetPlayer, this, duration));
        });
    }

    public void uncuffPlayer(@NotNull Player actorPlayer, @NotNull Player targetPlayer) {
        AttributeInstance attributeInstance = targetPlayer.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attributeInstance != null) {
            attributeInstance.removeModifier(handCuffedKey);
        }

        if (task != null) {
            task.cancel();
            task = null;
        }

        plugin.getToolRegistry().removeEffect(targetPlayer.getUniqueId(), this).thenAccept(ignored -> {
            Bukkit.getPluginManager().callEvent(new PlayerToolEffectRemovedEvent(
                    targetPlayer,
                    this,
                    PlayerToolEffectRemovedEvent.RemovalReason.MANUAL_REMOVAL,
                    actorPlayer
            ));
        });
    }

    @Override
    public @NotNull HandCuffsImp getCopy() {
        return new HandCuffsImp(plugin);
    }

    @Override
    public @NotNull Class<PlayerInteractAtEntityEvent> getEventClass() {
        return PlayerInteractAtEntityEvent.class;
    }

    @Override
    public void activate(@NotNull Player targetPlayer, @NotNull PlayerInteractAtEntityEvent event) {
        Player actorPlayer = event.getPlayer();
        plugin.getToolRegistry().isPlayerUnderEffect(targetPlayer.getUniqueId(), HandCuffs.class).thenAccept(underEffect -> {
            if (underEffect) {
                // Uncuff
                uncuffPlayer(actorPlayer, targetPlayer);
            } else {
                // Cuff
                cuffPlayer(actorPlayer, targetPlayer);
                task = new HandcuffTask(actorPlayer, targetPlayer, this);
                task.runTaskTimer(plugin, 0L, 20L);

                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (CrimePermission.JAIL_PLAYER.has(actorPlayer)) {
                        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(targetPlayer.getUniqueId()).thenAccept(record -> {
                            if (record.getWantedLevel() > 0) {
                                plugin.getServer().getScheduler().runTask(plugin, () -> {
                                    List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceRegionType.JAIL));
                                    JailListMenuConfig config = new JailListMenuConfig(plugin.getJailMenuConfigProvider().getJailListMenuConfig(), Map.of());

                                    JailListMenu menu = new JailListMenu(plugin, targetPlayer, jailRegions, config);
                                    io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
                                    if (dialog != null) {
                                        actorPlayer.showDialog(dialog);
                                    }
                                });
                            }
                        });
                    }
                });
            }
        });
    }

    @Override
    public long getEffectDurationMillis() {
        return (long) config.getEffectDurationMillis();
    }

    private @Nullable HandcuffTask getHandcuffTask() {
        return task;
    }

    public HandCuffsConfig getHandCuffsConfig() {
        return config;
    }

    @Override
    public Optional<BukkitRunnable> getRunnable() {
        return Optional.fromNullable(task);
    }

    private static class HandcuffTask extends BukkitRunnable {
        private final Player actorPlayer;
        private final Player targetPlayer;
        private final double followDistance;
        private final HandCuffsImp handCuffsImp;

        public HandcuffTask(@NotNull Player officer, @NotNull Player targetPlayer, @NotNull HandCuffsImp handCuffsImp) {
            this.actorPlayer = officer;
            this.targetPlayer = targetPlayer;
            this.followDistance = handCuffsImp.getHandCuffsConfig().getHandCuffFollowDistance();
            this.handCuffsImp = handCuffsImp;
        }

        @Override
        public void run() {
            if (!actorPlayer.isOnline() || !targetPlayer.isOnline() || actorPlayer.getWorld() != targetPlayer.getWorld()) {
                this.cancel();
                handCuffsImp.uncuffPlayer(actorPlayer, targetPlayer);
                //TODO fail roleplay
                return;
            }

            Location offLoc = actorPlayer.getLocation();
            Location crimLoc = targetPlayer.getLocation();

            Vector behindOffset = offLoc.getDirection().multiply(-followDistance);
            Location targetLoc = offLoc.clone().add(behindOffset);

            double distance = targetLoc.distance(crimLoc);

            if (distance > 0.5) {
                Vector pullVector = targetLoc.toVector().subtract(crimLoc.toVector());

                double strength = Math.min(distance * 0.25, 0.6);

                targetPlayer.setVelocity(pullVector.normalize().multiply(strength));
            }
        }
    }
}
