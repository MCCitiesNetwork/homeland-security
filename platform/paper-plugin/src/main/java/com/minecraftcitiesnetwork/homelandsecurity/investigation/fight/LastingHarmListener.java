package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.LastingHarm;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.WhoAnswers;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Learns who applied harm that lasts - a burn, withering, poison - at the one moment the server
 * says so, and tells {@link LastingHarm}. The damage that follows names nobody, so the recorder asks
 * {@code LastingHarm} whose it is.
 * <p>
 * A fire names whoever lit it as it is lit. A potion effect does not: the event that applies it
 * says only how it came - a splash, a cloud, an arrow - so whose it was is noted from the splash,
 * the cloud or the arrow's own hit, each of which comes just before on the same tick.
 */
public final class LastingHarmListener implements Listener {

    /** An effect with no end. Long enough to outlast any fight, and it still ends when cured. */
    private static final long NO_END_TICKS = 20L * 60L * 30L;

    private final @NotNull LastingHarm lastingHarm;
    private final @NotNull LawfulHits lawful;
    private final @NotNull LongSupplier currentTick;
    private final @NotNull Function<Entity, byte[]> causeBytes;
    private final @NotNull Function<EntityPotionEffectEvent, Optional<LastingHarm.Kind>> effectKinds;

    /** Whose potion or arrow reached each victim this tick. */
    private final @NotNull ThisTick<Thrown> thrownAt;

    /**
     * @param by    who answers for the potion, or nobody for one a witch or a dispenser threw
     * @param bytes the potion, as an attack stores an item
     * @param begunTick when what reached them was thrown, spread or fired: the harm's beginning
     */
    private record Thrown(@NotNull Optional<UUID> by, byte @NotNull [] bytes, long begunTick) {

        Thrown(@NotNull Optional<UUID> by, byte @NotNull [] bytes, long begunTick) {
            this.by = by;
            this.bytes = bytes.clone();
            this.begunTick = begunTick;
        }

        /** A copy: the record keeps its own, so nothing outside it can change what it holds. */
        @Override
        public byte @NotNull [] bytes() {
            return bytes.clone();
        }

        /** Equal when they hold the same bytes, not the same array. */
        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Thrown that && by.equals(that.by) && Arrays.equals(bytes, that.bytes)
                    && begunTick == that.begunTick;
        }

        @Override
        public int hashCode() {
            return Objects.hash(by, Arrays.hashCode(bytes), begunTick);
        }
    }

    private static final @NotNull Thrown NOBODY = new Thrown(Optional.empty(), ItemBytes.none(), 0L);

    /**
     * @param lawful      whether applying it was no crime there and then, as the recorder is given it
     * @param causeBytes  what an entity did it with, as an attack stores an item;
     *                    {@link #causeOf} in production. Taken, because reading an item takes a
     *                    running server
     * @param effectKinds which lasting harm an effect is, or empty for one that is none. Taken,
     *                    because an effect type cannot be read without a running server
     */
    public LastingHarmListener(@NotNull LastingHarm lastingHarm,
                               @NotNull LawfulHits lawful,
                               @NotNull LongSupplier currentTick,
                               @NotNull Function<Entity, byte[]> causeBytes,
                               @NotNull Function<EntityPotionEffectEvent, Optional<LastingHarm.Kind>> effectKinds) {
        this.lastingHarm = Objects.requireNonNull(lastingHarm, "lastingHarm");
        this.lawful = Objects.requireNonNull(lawful, "lawful");
        this.currentTick = Objects.requireNonNull(currentTick, "currentTick");
        this.thrownAt = new ThisTick<>(currentTick);
        this.causeBytes = Objects.requireNonNull(causeBytes, "causeBytes");
        this.effectKinds = Objects.requireNonNull(effectKinds, "effectKinds");
    }

    /** What an entity harmed somebody with: the item in a player's hand, or the potion thrown. */
    public static byte @NotNull [] causeOf(@NotNull Entity entity) {
        return switch (entity) {
            case Player player -> ItemBytes.of(player.getInventory().getItemInMainHand());
            case ThrownPotion potion -> ItemBytes.of(potion.getItem());
            default -> ItemBytes.none();
        };
    }

    /**
     * Which lasting harm an effect being applied is, read off its type. Compared, not read as text:
     * this is asked of every effect on every entity, a beacon's on each player in range included.
     */
    public static @NotNull Optional<LastingHarm.Kind> kindOf(@NotNull EntityPotionEffectEvent event) {
        PotionEffectType type = event.getModifiedType();
        if (type == PotionEffectType.WITHER) {
            return Optional.of(LastingHarm.Kind.WITHER);
        }
        return type == PotionEffectType.POISON ? Optional.of(LastingHarm.Kind.POISON) : Optional.empty();
    }

    /**
     * Somebody was set alight. One handler for every way of it, since they share an event: by an
     * entity - a Fire Aspect blade, a flaming arrow, lightning - or by a block or the sun.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCombust(@NotNull EntityCombustEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim) || !FightParticipants.isValid(victim)) {
            return;
        }
        if (event instanceof EntityCombustByEntityEvent byEntity) {
            int ticks = Math.round(event.getDuration() * 20.0F);
            // The server keeps the longer fire. A shorter one lit over it changes nothing, so the
            // burn stays whoever's it was: a tap from a second player does not take it over.
            if (victim.getFireTicks() > ticks) {
                return;
            }
            Entity combuster = byEntity.getCombuster();
            applied(victim, LastingHarm.Kind.BURN, WhoAnswers.forAttacker(combuster),
                    () -> causeBytes.apply(combuster), HarmBegun.at(combuster, currentTick.getAsLong()), ticks);
            return;
        }
        // Lava, a fire block, daylight. A new fire only if they were not already burning: stepping
        // through a flame does not take a burn away from whoever lit it.
        if (victim.getFireTicks() <= 0) {
            lastingHarm.ended(victim.getUniqueId(), LastingHarm.Kind.BURN);
        }
    }

    /** A splash potion landed. Fired before its effects are applied, which is when they ask. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSplash(@NotNull PotionSplashEvent event) {
        ThrownPotion potion = event.getPotion();
        thrown(event.getAffectedEntities(), WhoAnswers.forAttacker(potion), () -> causeBytes.apply(potion), potion);
    }

    /** A lingering cloud reached somebody. Fired before its effects are applied. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCloud(@NotNull AreaEffectCloudApplyEvent event) {
        Optional<UUID> owner = event.getEntity().getSource() instanceof Entity source
                ? WhoAnswers.forAttacker(source)
                : Optional.empty();
        thrown(event.getAffectedEntities(), owner, ItemBytes::none, event.getEntity());
    }

    /**
     * An arrow landed. A tipped one applies its effect straight after, and this is the one moment
     * that says whose arrow it was.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArrow(@NotNull EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof AbstractArrow arrow && event.getEntity() instanceof LivingEntity victim
                && FightParticipants.isValid(victim)) {
            thrown(List.of(victim), WhoAnswers.forAttacker(arrow), ItemBytes::none, arrow);
        }
    }

    /** Whose potion or arrow reached them this tick, or nobody's. */
    private @NotNull Thrown thrownTo(@NotNull UUID victimId) {
        return thrownAt.seen(victimId).orElse(NOBODY);
    }

    /**
     * Notes whose potion reached whom. Only for a victim this plugin follows: a cloud asks every
     * few ticks about every creature standing in it. A potion nobody answers for is noted too, as
     * nobody's. Left unnoted, a witch's potion landing on the tick a player's had was read as the
     * player's.
     *
     * @param bytes the potion as an attack stores an item, read only when there is somebody to note
     * @param from  what reached them, whose age says when it was thrown
     */
    private void thrown(@NotNull Collection<LivingEntity> reached, @NotNull Optional<UUID> by,
                        @NotNull Supplier<byte[]> bytes, @NotNull Entity from) {
        Thrown thrown = by.isEmpty() ? NOBODY : null;
        for (LivingEntity victim : reached) {
            if (!FightParticipants.isValid(victim)) {
                continue;
            }
            if (thrown == null) {
                thrown = new Thrown(by, bytes.get(), HarmBegun.at(from, currentTick.getAsLong()));
            }
            thrownAt.note(victim.getUniqueId(), thrown);
        }
    }

    /** Withering or poison was applied to somebody, changed, or ended. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEffect(@NotNull EntityPotionEffectEvent event) {
        Optional<LastingHarm.Kind> known = effectKinds.apply(event);
        if (known.isEmpty() || !(event.getEntity() instanceof LivingEntity victim) || !FightParticipants.isValid(victim)) {
            return;
        }
        LastingHarm.Kind kind = known.get();
        // Null when the effect was cured or ran out.
        PotionEffect now = event.getNewEffect();
        if (now == null) {
            lastingHarm.ended(victim.getUniqueId(), kind);
            return;
        }

        // A splash, a cloud and an arrow each said whose it was just before, on this tick. Anything
        // else - a creature's bite, a beacon, a command - is nobody's.
        Thrown thrown = switch (event.getCause()) {
            case POTION_SPLASH, AREA_EFFECT_CLOUD, ARROW -> thrownTo(victim.getUniqueId());
            default -> NOBODY;
        };
        applied(victim, kind, thrown.by(), thrown::bytes, thrown.begunTick(), now.getDuration() < 0 ? NO_END_TICKS : now.getDuration());
    }

    /**
     * Notes who applied it, or that nobody did: a creature, a witch, a beacon. Then what hurts them
     * from here is not the doing of whoever applied it before.
     *
     * @param bytes     what it was done with, read only once somebody is found to answer for it
     * @param begunTick when it was begun: as it lands for a blade, when it was fired for an arrow
     */
    private void applied(@NotNull LivingEntity victim, @NotNull LastingHarm.Kind kind, @NotNull Optional<UUID> by,
                         @NotNull Supplier<byte[]> bytes, long begunTick, long durationTicks) {
        UUID victimId = victim.getUniqueId();
        UUID victimSide = WhoAnswers.forVictim(victim);
        // The same player on both sides is their own business: their own potion, their own pet.
        if (by.isEmpty() || by.get().equals(victimSide)) {
            lastingHarm.ended(victimId, kind);
            return;
        }
        lastingHarm.applied(victimId, kind, by.get(), bytes.get(), begunTick, currentTick.getAsLong(), durationTicks,
                lawful.lawfulness(victimId, victimSide, by.get(), victim.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(@NotNull EntityDeathEvent event) {
        lastingHarm.forget(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        lastingHarm.forget(event.getPlayer().getUniqueId());
    }
}
