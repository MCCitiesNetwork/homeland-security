package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.Server;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Hands the values of every damage event nothing cancelled to the {@link FightRecorder}, which
 * writes the attack, and gives the kill to whoever the recorder charged harm with no attacker to.
 * <p>
 * It reads from the event who was hurt, by what and how much. Both handlers are MONITOR and skip a
 * cancelled event. Whose doing the hit is, whether it was lawful and what it is written as are the
 * recorder's.
 */
public final class DamageRecordListener implements Listener {

    private final @NotNull Server server;
    private final @NotNull FightRecorder recorder;

    public DamageRecordListener(@NotNull Server server, @NotNull FightRecorder recorder) {
        this.server = Objects.requireNonNull(server, "server");
        this.recorder = Objects.requireNonNull(recorder, "recorder");
    }

    /**
     * Damage no entity dealt. The server hands this handler every hit an entity dealt too, which the next one
     * reads. MONITOR, so a protection plugin that cancels the damage at HIGH is seen to have.
     * <p>
     * Gives the kill to whoever the recorder charged the harm to, the way a punch would have: the kill
     * limit, the kill statistics and other plugins read the killer off the entity. It is the recorder's
     * own answer for this harm, so no listener reads what another wrote on the same event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(@NotNull EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;
        recorder.recordHarm(victim, event.getDamageSource(), event.getFinalDamage())
                .map(server::getPlayer)
                .ifPresent(victim::setKiller);
    }

    /**
     * MONITOR, so the hit is read once nothing can still cancel it. WeaponMechanics cancels a swing
     * made with a gun in hand at HIGHEST; read at NORMAL, every such swing was written as a melee
     * hit that never landed.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim)) return;
        recorder.recordHit(victim, event.getDamager(), event.getDamageSource(), event.getDamage(), event.getFinalDamage(),
                event.getCause() == EntityDamageEvent.DamageCause.THORNS);
    }
}
