package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerKilledEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillLimitManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Enforces the {@link KillLimitManager}'s blocks: a blocked attacker's damage is cancelled at the
 * door, whatever shape it arrives in - a direct hit, an arrow, an attack pet, a primed TNT.
 * <p>
 * Kills are counted from {@link PlayerKilledEvent}, which the death listener fires once the killing
 * blow is marked: whether a kill counts depends on whether the killer was defending, and that is read
 * off the killing blow. Counted from a death handler of its own, the answer depended on which of the
 * two handlers happened to run first.
 * <p>
 * LOWEST priority, so the fight recorder and everything downstream (all {@code ignoreCancelled})
 * never see a hit that legally never happened. Nothing is blocked where killing is not a crime -
 * {@code CrimeScope} says where - since no kill there would count.
 */
public class KillLimitListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public KillLimitListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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

        KillLimitManager manager = manager();
        if (manager == null) {
            return;
        }

        UUID attackerId = attacker.getUniqueId();
        UUID victimId = victim.getUniqueId();

        boolean pairBlocked = manager.isPairBlocked(attackerId, victimId);
        if (!pairBlocked && !manager.isTotalBlocked(attackerId)) {
            return;
        }

        // Asked only of a hit the limit would block, because nearly every hit is not and this is the
        // question that can cost a WorldGuard query. Config unavailable resolves to a crime there, so
        // the limit applies - the safe direction for a protection rule.
        if (!plugin.getCrimeScope().isCrime(victimId, attackerId, victim.getLocation())) {
            return;
        }

        event.setCancelled(true);
        if (!manager.shouldNotifyBlocked(attackerId)) {
            return;
        }

        if (pairBlocked) {
            Messages.send(attacker, MessageKeys.KILL_LIMIT_PAIR_BLOCKED,
                    Messages.value("player", victim.getName()),
                    Messages.value("remaining", DurationUtil.format(manager.remainingPairMs(attackerId, victimId))));
        } else {
            Messages.send(attacker, MessageKeys.KILL_LIMIT_TOTAL_BLOCKED,
                    Messages.value("remaining", DurationUtil.format(manager.remainingTotalMs(attackerId))));
        }
    }

    /**
     * Counts a kill toward the killer's limit, unless the killer was defending - themselves, or
     * somebody the victim was attacking. Somebody who keeps getting attacked must not lose the right
     * to hit back by winning.
     */
    @EventHandler
    public void onPlayerKilled(@NotNull PlayerKilledEvent event) {
        Player victim = event.getVictim();
        Player killer = event.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (SelfDefenceResolver.wasDefending(event.getFight(), victim.getUniqueId(), killer.getUniqueId(), event.getRule())) {
            return;
        }

        KillLimitManager manager = manager();
        if (manager != null) {
            manager.recordKill(killer, victim.getUniqueId(), victim.getName());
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

    private @Nullable KillLimitManager manager() {
        try {
            return plugin.getKillLimitManager();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
