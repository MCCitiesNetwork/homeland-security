package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardBlame;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardRules;
import net.democracycraft.homelandSecurity.internal.util.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Sees the two ways a player moves somebody that are not damage - the pull of a fishing rod, the
 * blast of a wind charge - and follows whoever {@link HazardBlame} is following until they land.
 * <p>
 * Neither reaches the damage recorder, because neither hurts. Both are handed to it to write, so
 * there is still one place an attack is written.
 * <p>
 * Also a tick task: one look a tick at each person being followed, to see whether they have left
 * the ground or come back to it. Somebody is followed for a second after an ordinary hit and until
 * they land after one that threw them, so there is usually nobody to look at.
 */
public final class HazardBlameListener implements Listener, Runnable {

    /** Moving yourself. What follows is your own doing, whoever hit you a moment before. */
    private static final Set<TeleportCause> OWN_MOVES =
            Set.of(TeleportCause.ENDER_PEARL, TeleportCause.CONSUMABLE_EFFECT, TeleportCause.COMMAND);

    private final Server server;
    private final HazardBlame hazardBlame;
    private final DamageRecordListener recorder;
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;
    private final LongSupplier currentTick;
    private final Supplier<byte[]> windChargeItem;
    private final Function<DamageSource, Hazard> hazards;

    /**
     * The tick each player's last wind charge burst on. The blast that follows names only the
     * thrower, and so does the blast of TNT they lit; the burst is what says which it was.
     */
    private final Map<UUID, Long> windChargeBursts = new HashMap<>();

    /**
     * @param recorder        writes the pull and the blast, as it writes every other attack
     * @param lifecycleConfig a supplier, never a value: {@code /hs reload} swaps the instance
     * @param windChargeItem  a wind charge as an attack stores an item. A blast has no item of its
     *                        own to read, and building one takes a running server
     * @param hazards         which hazard dealt some damage, as the recorder is given it
     */
    public HazardBlameListener(@NotNull Server server,
                               @NotNull HazardBlame hazardBlame,
                               @NotNull DamageRecordListener recorder,
                               @NotNull Supplier<InvestigationLifecycleConfig> lifecycleConfig,
                               @NotNull LongSupplier currentTick,
                               @NotNull Supplier<byte[]> windChargeItem,
                               @NotNull Function<DamageSource, Hazard> hazards) {
        this.hazards = Objects.requireNonNull(hazards, "hazards");
        this.windChargeItem = Objects.requireNonNull(windChargeItem, "windChargeItem");
        this.server = Objects.requireNonNull(server, "server");
        this.hazardBlame = Objects.requireNonNull(hazardBlame, "hazardBlame");
        this.recorder = Objects.requireNonNull(recorder, "recorder");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
    }

    /** Fired as the rod is reeled in with somebody on the hook, just before it pulls them. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(@NotNull PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_ENTITY) {
            return;
        }
        if (!(event.getCaught() instanceof LivingEntity victim) || !FightParticipants.isValid(victim)) {
            return;
        }
        Player fisher = event.getPlayer();
        EquipmentSlot hand = event.getHand();
        ItemStack rod = hand == null
                ? fisher.getInventory().getItemInMainHand()
                : fisher.getInventory().getItem(hand);
        recordMove(fisher, victim, ItemBytes.of(rod), ItemBytes.none());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        if (event.getEntity() instanceof WindCharge windCharge && windCharge.getShooter() instanceof Player thrower) {
            windChargeBursts.put(thrower.getUniqueId(), currentTick.getAsLong());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKnockback(@NotNull EntityKnockbackByEntityEvent event) {
        if (event.getCause() != EntityKnockbackEvent.Cause.EXPLOSION || !(event.getHitBy() instanceof Player thrower)) {
            return;
        }
        Long burstAt = windChargeBursts.get(thrower.getUniqueId());
        if (burstAt == null || burstAt != currentTick.getAsLong()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        // A server that switches explosion knockback off still fires the event, with nothing in it.
        if (!FightParticipants.isValid(victim) || event.getKnockback().lengthSquared() == 0.0D) {
            return;
        }
        byte[] windCharge = windChargeItem.get();
        recordMove(thrower, victim, windCharge, windCharge);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(@NotNull PlayerTeleportEvent event) {
        if (OWN_MOVES.contains(event.getCause())) {
            hazardBlame.interrupted(event.getPlayer().getUniqueId());
        }
    }

    /**
     * Gives the kill to whoever the hazard was just charged to, the way a punch would have: the
     * kill limit, the kill statistics and other plugins all read the killer off the entity.
     * <p>
     * It reads the charge the recorder made for this same damage and makes none of its own. MONITOR,
     * so that damage something cancelled credits nobody.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHazardDamage(@NotNull EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent || !(event.getEntity() instanceof LivingEntity victim)) {
            return;
        }
        Hazard hazard = hazards.apply(event.getDamageSource());
        if (hazard == null || event.getFinalDamage() <= 0.0D) {
            return;
        }
        hazardBlame.chargedOn(victim.getUniqueId(), hazard, currentTick.getAsLong())
                .map(server::getPlayer)
                .ifPresent(victim::setKiller);
    }

    @Override
    public void run() {
        long tick = currentTick.getAsLong();
        windChargeBursts.values().removeIf(burstAt -> burstAt < tick);

        HazardRule rule = HazardRules.from(lifecycleConfig);
        for (UUID victimId : hazardBlame.followed()) {
            if (!(server.getEntity(victimId) instanceof LivingEntity victim) || victim.isDead()) {
                hazardBlame.forget(victimId);
                continue;
            }
            hazardBlame.observe(victimId, endsFall(victim), tick, rule);
        }
    }

    /**
     * Writes a pull or a blast as a hit that dealt nothing. Doing it to yourself is written
     * nowhere, as no self-damage is, but it is your own flight from then on.
     */
    private void recordMove(@NotNull Player mover, @NotNull LivingEntity victim, byte @NotNull [] itemBytes, byte @NotNull [] thrownBytes) {
        UUID victimId = victim.getUniqueId();
        if (mover.getUniqueId().equals(victimId)) {
            hazardBlame.interrupted(victimId);
            return;
        }
        if (!HazardRules.from(lifecycleConfig).enabled()) {
            return;
        }
        Location from = mover.getLocation();
        Location at = victim.getLocation();
        double distance = Objects.equals(from.getWorld(), at.getWorld()) ? from.distance(at) : 0.0D;

        recorder.recordHarmlessHit(ProjectileAttackDto.of(
                TimestampDto.now(),
                mover.getUniqueId(),
                victimId,
                LocationDto.of(at),
                false,
                0.0D,
                false,
                itemBytes,
                thrownBytes,
                distance,
                from.getYaw(),
                from.getPitch()));
    }

    /** Whether they are on something that ends a fall. */
    private static boolean endsFall(@NotNull LivingEntity entity) {
        return entity.isOnGround() || entity.isInWater() || entity.isInLava() || entity.isClimbing();
    }
}
