package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardBlame;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardRules;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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
public final class HazardBlameListener implements Listener {

    /** Moving yourself. What follows is your own doing, whoever hit you a moment before. */
    private static final @NotNull Set<TeleportCause> OWN_MOVES =
            Set.of(TeleportCause.ENDER_PEARL, TeleportCause.CONSUMABLE_EFFECT, TeleportCause.COMMAND);

    private final @NotNull Server server;
    private final @NotNull HazardBlame hazardBlame;
    private final @NotNull FightRecorder recorder;
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;
    private final @NotNull LongSupplier currentTick;
    /** A wind charge as an attack stores an item, made once: it never changes. */
    private final byte @NotNull [] windCharge;

    /**
     * The tick each player's wind charge was thrown on, for the one that burst this tick. The blast
     * that follows names only the thrower, and so does the blast of TNT they lit; the burst is what
     * says which it was. The harm of the blast was begun when it was thrown.
     */
    private final @NotNull ThisTick<Long> windChargeBursts;

    /**
     * @param recorder        writes the pull and the blast, as it writes every other attack
     * @param lifecycleConfig a supplier, never a value: {@code /hs reload} swaps the instance
     * @param windCharge      a wind charge as an attack stores an item. A blast has no item of its
     *                        own to read, so whoever builds this makes one, once
     */
    public HazardBlameListener(@NotNull Server server,
                               @NotNull HazardBlame hazardBlame,
                               @NotNull FightRecorder recorder,
                               @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig,
                               @NotNull LongSupplier currentTick,
                               byte @NotNull [] windCharge) {
        this.windCharge = Objects.requireNonNull(windCharge, "windCharge");
        this.server = Objects.requireNonNull(server, "server");
        this.hazardBlame = Objects.requireNonNull(hazardBlame, "hazardBlame");
        this.recorder = Objects.requireNonNull(recorder, "recorder");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
        this.windChargeBursts = new ThisTick<>(currentTick);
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
        // A rod pulls as it is reeled in: begun now.
        recordMove(fisher, victim, Optional.ofNullable(rod).map(ItemBytes::of).orElseGet(ItemBytes::none), ItemBytes.none(),
                currentTick.getAsLong());

        // A rod pulls them toward whoever holds it.
        Location from = victim.getLocation();
        Location to = Positions.of(fisher);
        hazardBlame.pushed(victim.getUniqueId(), currentTick.getAsLong(), from.getX(), from.getZ(),
                to.getX() - from.getX(), to.getZ() - from.getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(@NotNull ProjectileHitEvent event) {
        if (event.getEntity() instanceof WindCharge windCharge && windCharge.getShooter() instanceof Player thrower) {
            long now = currentTick.getAsLong();
            windChargeBursts.note(thrower.getUniqueId(), HarmBegun.at(windCharge, now));
        }
    }

    /**
     * Something knocked somebody back. A wind charge's blast is written as its thrower's, since it
     * is no damage and reaches the recorder no other way. Then, for any knockback, the hazard rule
     * is told which way it sent them: the server says so here and nowhere else, and it comes just
     * after the hit it belongs to, on the same tick.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKnockback(@NotNull EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim) || !FightParticipants.isValid(victim)) {
            return;
        }
        Vector knockback = event.getKnockback();
        // A server that switches explosion knockback off still fires the event, with nothing in it.
        if (knockback.lengthSquared() == 0.0D) {
            return;
        }
        if (event instanceof EntityKnockbackByEntityEvent byEntity && isWindChargeOf(byEntity)) {
            byte[] charge = windCharge;
            Player thrower = (Player) byEntity.getHitBy();
            recordMove(thrower, victim, charge, charge,
                    windChargeBursts.seen(thrower.getUniqueId()).orElse(currentTick.getAsLong()));
        }
        Location from = victim.getLocation();
        hazardBlame.pushed(victim.getUniqueId(), currentTick.getAsLong(), from.getX(), from.getZ(),
                knockback.getX(), knockback.getZ());
    }

    /** Whether this blast is the wind charge its thrower burst on this tick. */
    private boolean isWindChargeOf(@NotNull EntityKnockbackByEntityEvent event) {
        if (event.getCause() != EntityKnockbackEvent.Cause.EXPLOSION || !(event.getHitBy() instanceof Player thrower)) {
            return false;
        }
        return windChargeBursts.seen(thrower.getUniqueId()).isPresent();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(@NotNull PlayerTeleportEvent event) {
        if (OWN_MOVES.contains(event.getCause())) {
            hazardBlame.interrupted(event.getPlayer().getUniqueId());
        }
    }

    public void tick() {
        long tick = currentTick.getAsLong();
        HazardRule rule = HazardRules.from(lifecycleConfig);
        for (UUID victimId : hazardBlame.followed()) {
            if (!(server.getEntity(victimId) instanceof LivingEntity victim) || victim.isDead()) {
                hazardBlame.forget(victimId);
                continue;
            }
            Location at = victim.getLocation();
            hazardBlame.seenAt(victimId, at.getX(), at.getZ());
            hazardBlame.observe(victimId, endsFall(victim), tick, rule);
        }
    }

    /**
     * Writes a pull or a blast as a hit that dealt nothing. Doing it to yourself is written
     * nowhere, as no self-damage is, but it is your own flight from then on.
     *
     * @param begunTick when it was begun: reeled in, or thrown
     */
    private void recordMove(@NotNull Player mover, @NotNull LivingEntity victim, byte @NotNull [] itemBytes, byte @NotNull [] thrownBytes,
                            long begunTick) {
        UUID victimId = victim.getUniqueId();
        if (mover.getUniqueId().equals(victimId)) {
            hazardBlame.interrupted(victimId);
            return;
        }
        if (!HazardRules.from(lifecycleConfig).enabled()) {
            return;
        }
        Location from = Positions.of(mover);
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
                from.getPitch()), Optional.of(mover.getUniqueId()), victim, begunTick);
    }

    /** Whether they are on something that ends a fall. */
    private static boolean endsFall(@NotNull LivingEntity entity) {
        return entity.isOnGround() || entity.isInWater() || entity.isInLava() || entity.isClimbing();
    }
}
