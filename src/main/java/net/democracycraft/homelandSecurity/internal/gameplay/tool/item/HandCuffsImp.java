package net.democracycraft.homelandSecurity.internal.gameplay.tool.item;

import com.google.common.base.Optional;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.HandCuffs;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ItemToolImp;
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

public class HandCuffsImp extends ItemToolImp<HandCuffsConfig, PlayerInteractAtEntityEvent> implements HandCuffs {

    private final NamespacedKey handCuffedKey;

    private @Nullable HandcuffTask task = null;

    public HandCuffsImp(@NotNull HandCuffsConfig config, @NotNull ItemStack itemStack, @NotNull HomelandSecurity plugin) {
        super(config, itemStack, PlayerInteractAtEntityEvent.class, plugin);
        this.handCuffedKey = new NamespacedKey(config.getNamespace(), config.getKey());
    }

    public void cuffPlayer(@NotNull Player targetPlayer) {
        AttributeInstance attributeInstance = targetPlayer.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attributeInstance != null) {
            attributeInstance.addModifier(new AttributeModifier(handCuffedKey, -1.0, AttributeModifier.Operation.ADD_SCALAR));
        }
    }

    public void uncuffPlayer(@NotNull Player targetPlayer) {
        AttributeInstance attributeInstance = targetPlayer.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attributeInstance != null) {
            attributeInstance.removeModifier(handCuffedKey);
        }

        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @Override
    public @NotNull HandCuffsImp getCopy() {
        return new HandCuffsImp(config, this.getItemStack().clone(), plugin);
    }

    @Override
    public @NotNull Class<PlayerInteractAtEntityEvent> getEventClass() {
        return PlayerInteractAtEntityEvent.class;
    }

    @Override
    public void activate(@NotNull Player targetPlayer, @NotNull PlayerInteractAtEntityEvent event) {
        if(task != null){
            // Already handcuffed someone

            // Uncuff them
            // TODO Dialog to confirm uncuffing
            uncuffPlayer(targetPlayer);
            return;
        }
        Player actorPlayer = event.getPlayer();
        cuffPlayer(targetPlayer);
        task = new HandcuffTask(actorPlayer, targetPlayer, this);
        task.runTask(plugin);
    }

    @Override
    public long getEffectDurationMillis() {
        return config.getEffectDurationMillis();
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

        public HandcuffTask(Player officer, Player targetPlayer, HandCuffsImp handCuffsImp) {
            this.actorPlayer = officer;
            this.targetPlayer = targetPlayer;
            this.followDistance = handCuffsImp.getHandCuffsConfig().getHandCuffFollowDistance();
            this.handCuffsImp = handCuffsImp;
        }

        @Override
        public void run() {
            if (!actorPlayer.isOnline() || !targetPlayer.isOnline() || actorPlayer.getWorld() != targetPlayer.getWorld()) {
                this.cancel();
                handCuffsImp.uncuffPlayer(targetPlayer);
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
