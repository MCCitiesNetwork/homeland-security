package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillLimitManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Feeds player kills into the {@link KillLimitManager} and enforces its blocks: a blocked
 * attacker's damage is cancelled at the door, whatever shape it arrives in - a direct hit, an
 * arrow, an attack pet, a primed TNT.
 * <p>
 * LOWEST priority on the damage side, so the fight recorder and everything downstream (all
 * {@code ignoreCancelled}) never see a hit that legally never happened. Both sides gate on the
 * investigation worlds - elsewhere kills neither count nor block - and on kill consent: a
 * victim who consented opted out of the protection along with the case.
 */
public class KillLimitListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public KillLimitListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(@NotNull PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (!isInvestigationWorld(victim.getWorld()) || hasConsented(victim)) {
            return;
        }

        KillLimitManager manager = manager();
        if (manager != null) {
            manager.recordKill(killer, victim.getUniqueId(), victim.getName());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = attackingPlayer(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (!isInvestigationWorld(victim.getWorld()) || hasConsented(victim)) {
            return;
        }

        KillLimitManager manager = manager();
        if (manager == null) {
            return;
        }

        if (manager.isPairBlocked(attacker.getUniqueId(), victim.getUniqueId())) {
            event.setCancelled(true);
            if (manager.shouldNotifyBlocked(attacker.getUniqueId())) {
                Messages.send(attacker, MessageKeys.KILL_LIMIT_PAIR_BLOCKED,
                        Messages.value("player", victim.getName()),
                        Messages.value("remaining", DurationUtil.format(
                                manager.remainingPairMs(attacker.getUniqueId(), victim.getUniqueId()))));
            }
            return;
        }

        if (manager.isTotalBlocked(attacker.getUniqueId())) {
            event.setCancelled(true);
            if (manager.shouldNotifyBlocked(attacker.getUniqueId())) {
                Messages.send(attacker, MessageKeys.KILL_LIMIT_TOTAL_BLOCKED,
                        Messages.value("remaining", DurationUtil.format(
                                manager.remainingTotalMs(attacker.getUniqueId()))));
            }
        }
    }

    /** The player behind a damaging entity, whatever shape the damage took. */
    private static @Nullable Player attackingPlayer(@NotNull Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        if (damager instanceof Tameable tameable && tameable.getOwner() instanceof Player owner) {
            return owner;
        }
        if (damager instanceof TNTPrimed tnt && tnt.getSource() instanceof Player igniter) {
            return igniter;
        }
        return null;
    }

    /**
     * Whether this world runs investigations at all. Config unavailable resolves to allowed,
     * matching the death listener's stance - but here fail-open means the limit APPLIES, which
     * is the safe direction for a protection rule.
     */
    private boolean isInvestigationWorld(@NotNull World world) {
        try {
            return plugin.getClueCollector().getClueCollectorConfig().isInvestigationWorld(world);
        } catch (IllegalStateException configNotLoaded) {
            return true;
        }
    }

    /** A victim who consented to being killed opted out of the kill limit protection too. */
    private boolean hasConsented(@NotNull Player victim) {
        try {
            return plugin.getKillConsentManager().hasConsented(victim.getUniqueId());
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    private @Nullable KillLimitManager manager() {
        try {
            return plugin.getKillLimitManager();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
