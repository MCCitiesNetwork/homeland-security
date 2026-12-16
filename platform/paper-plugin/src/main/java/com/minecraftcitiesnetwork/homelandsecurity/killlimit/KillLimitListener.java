package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CrimeScope;
import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PlayerKilledEvent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Enforces the {@link KillLimitManager}'s blocks: a blocked attacker's damage is cancelled at the
 * door, whatever shape it arrives in - a direct hit, an arrow, an attack pet, a primed TNT. So is
 * what moves somebody without damaging them, the pull of a fishing rod and the blast of a wind
 * charge: a fall they are sent on is a killing like any other, and with only damage blocked, a
 * blocked player could go on killing by launching.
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
public final class KillLimitListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<CrimeScope> crimeScope;
    private final @NotNull Supplier<KillLimitManager> killLimitManager;

    public KillLimitListener(@NotNull Plugin plugin, @NotNull Supplier<CrimeScope> crimeScope, @NotNull Supplier<KillLimitManager> killLimitManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.crimeScope = crimeScope;
        this.killLimitManager = killLimitManager;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (attackingPlayer(event).filter(attacker -> isBlocked(attacker, victim)).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFish(@NotNull PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_ENTITY
                && event.getCaught() instanceof Player victim
                && isBlocked(event.getPlayer(), victim)) {
            // Cancelled here, the rod reels in and pulls nobody.
            event.setCancelled(true);
        }
    }

    /**
     * Any blast, not only a wind charge's. A blocked attacker's TNT already deals no damage; it
     * should not throw the victim off a cliff either.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBlast(@NotNull EntityKnockbackByEntityEvent event) {
        if (event.getCause() == EntityKnockbackEvent.Cause.EXPLOSION
                && event.getEntity() instanceof Player victim
                && event.getHitBy() instanceof Player attacker
                && isBlocked(attacker, victim)) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether the limit stops this attacker doing anything to this victim, telling the attacker so
     * when it does.
     */
    private boolean isBlocked(@NotNull Player attacker, @NotNull Player victim) {
        if (attacker.getUniqueId().equals(victim.getUniqueId())) {
            return false;
        }

        Optional<KillLimitManager> loaded = manager();
        if (loaded.isEmpty()) {
            return false;
        }
        KillLimitManager manager = loaded.orElseThrow();

        UUID attackerId = attacker.getUniqueId();
        UUID victimId = victim.getUniqueId();

        boolean pairBlocked = manager.isPairBlocked(attackerId, victimId);
        if (!pairBlocked && !manager.isTotalBlocked(attackerId)) {
            return false;
        }

        // Asked only of a hit the limit would block, because nearly every hit is not and this is the
        // question that can cost a WorldGuard query. Config unavailable resolves to a crime there, so
        // the limit applies - the safe direction for a protection rule.
        if (!crimeScope.get().isCrime(victimId, attackerId, Positions.of(victim))) {
            return false;
        }

        if (!manager.shouldNotifyBlocked(attackerId)) {
            return true;
        }

        if (pairBlocked) {
            Messages.send(attacker, MessageKeys.KILL_LIMIT_PAIR_BLOCKED,
                    Messages.value("player", victim.getName()),
                    Messages.value("remaining", DurationUtil.format(manager.remainingPairMs(attackerId, victimId))));
        } else {
            Messages.send(attacker, MessageKeys.KILL_LIMIT_TOTAL_BLOCKED,
                    Messages.value("remaining", DurationUtil.format(manager.remainingTotalMs(attackerId))));
        }
        return true;
    }

    /**
     * Counts a kill toward the limit of everyone it counts for, unless they were defending -
     * themselves, or somebody the victim was attacking. Somebody who keeps getting attacked must not
     * lose the right to hit back by winning.
     * <p>
     * Each is judged on their own, the way the wanted award is: one of them defending does not
     * clear the others, and the others attacking does not convict the one who defended.
     */
    @EventHandler
    public void onPlayerKilled(@NotNull PlayerKilledEvent event) {
        Player victim = event.victim();
        Optional<KillLimitManager> loaded = manager();
        if (loaded.isEmpty()) {
            return;
        }
        KillLimitManager manager = loaded.orElseThrow();

        for (Player killer : event.killers()) {
            if (killer.getUniqueId().equals(victim.getUniqueId())) {
                continue;
            }
            if (SelfDefenceResolver.wasDefending(event.fight(), victim.getUniqueId(), killer.getUniqueId(), event.rule())) {
                continue;
            }
            manager.recordKill(killer, victim.getUniqueId(), victim.getName());
        }
    }

    /**
     * The player behind a damaging entity, whatever shape the damage took: by the one rule for who
     * answers, so the limit blocks exactly what a case would be opened over.
     */
    private @NotNull Optional<Player> attackingPlayer(@NotNull EntityDamageByEntityEvent event) {
        return WhoAnswers.forDamage(event.getDamageSource(), event.getDamager()).map(plugin.getServer()::getPlayer);
    }

    private @NotNull Optional<KillLimitManager> manager() {
        try {
            return Optional.of(killLimitManager.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
