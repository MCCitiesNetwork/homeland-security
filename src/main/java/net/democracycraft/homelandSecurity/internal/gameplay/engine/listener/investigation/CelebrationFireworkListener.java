package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation;

import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import org.bukkit.entity.Firework;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

/**
 * Strips the damage off the fireworks this plugin launches for show.
 * <p>
 * A firework carrying explosion effects hurts every entity within about five blocks when it goes
 * off, and the solve celebration launches its fireworks at the detective's own feet - so without
 * this, closing a case would injure the detective who closed it, and anyone standing with them.
 * <p>
 * Only fireworks marked with {@link HomelandSecurityNamespacedKey#CELEBRATION_FIREWORK} are touched:
 * a firework a player shot at someone still hurts exactly as much as it always did.
 */
public class CelebrationFireworkListener implements Listener {

    /**
     * Cancels damage dealt by a celebration firework.
     * <p>
     * Cancelling the damage removes the knockback with it, since the shove is part of taking the
     * hit - which is what makes the burst purely cosmetic rather than merely survivable.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCelebrationFireworkDamage(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Firework firework)) {
            return;
        }

        if (!firework.getPersistentDataContainer()
                .has(HomelandSecurityNamespacedKey.CELEBRATION_FIREWORK.getKey(), PersistentDataType.BYTE)) {
            return;
        }

        event.setCancelled(true);
    }
}
