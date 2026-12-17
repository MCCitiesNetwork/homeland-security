package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Whose doing harm is that goes on after the hit that began it: a burn, withering, poison.
 * <p>
 * Each time one of these hurts somebody the damage has no attacker on it. The server knows who
 * began it only as it is applied - who set them alight, whose potion or arrow it was - so that is
 * remembered here, and every time it hurts them afterwards is charged to that player until it ends.
 * <p>
 * A burn used to be charged through {@link HazardBlame}, as a hazard that started just after a hit.
 * That counts for a few seconds from the hit, which is right for lava somebody was knocked into and
 * wrong for a fire somebody lit: Fire Aspect II burns for eight seconds, and its last three were
 * nobody's. A duellist who died in them died outside the duel, and outside one the killer was not
 * named. Withering and poison were never charged to anybody.
 * <p>
 * In ticks, like {@link HazardBlame}: an attack's timestamp is a whole second. Holds no attacks and
 * touches no server, so it is the rule and nothing else. Main thread only.
 */
public final class LastingHarm {

    /** What can go on hurting somebody after it is applied. */
    public enum Kind {
        BURN(Hazard.FIRE),
        WITHER(Hazard.WITHER),
        POISON(Hazard.POISON);

        private final @NotNull Hazard hazard;

        Kind(@NotNull Hazard hazard) {
            this.hazard = hazard;
        }

        /** The hazard an attack of this kind is recorded as. */
        public @NotNull Hazard hazard() {
            return hazard;
        }

        /**
         * The kind behind a Minecraft damage type, or empty when the damage is none of these.
         * <p>
         * Burning is {@code on_fire} alone: {@code in_fire} is standing in a fire, which is a
         * hazard somebody may have been knocked into and not a burn somebody lit. Poison hurts as
         * plain {@code magic}, which other things deal too, so it is only ever charged while a
         * poison somebody applied is still running.
         *
         * @param damageTypeKey the key of the damage type without its namespace
         */
        public static @NotNull Optional<Kind> ofDamageType(@NotNull String damageTypeKey) {
            return switch (damageTypeKey.toLowerCase(Locale.ROOT)) {
                case "on_fire" -> Optional.of(BURN);
                case "wither" -> Optional.of(WITHER);
                case "magic" -> Optional.of(POISON);
                default -> Optional.empty();
            };
        }
    }

    /**
     * Harm somebody applied, for as long as it lasts.
     *
     * @param attacker   who answers for it
     * @param causeBytes what they did it with, as an attack stores a weapon; empty for none
     * @param appliedTick when it was begun: set alight, withered, poisoned, or knocked into the lava
     *                   that set them alight. Which life of the attacker it is of reads from here
     * @param untilTick  when it runs out, if nothing ends it sooner
     * @param lawfulness why it was no crime as it was applied, or that it was one. It is judged as it was, whatever
     *                   has changed by the time it hurts them: a duel can run out while they burn
     * @param attackerLife which life of the attacker it is of, where that was known as it was applied -
     *                   a burn lava set, of the life of the knock that sent them in; empty to read it
     *                   from {@code appliedTick}
     */
    public record Applied(@NotNull UUID attacker, byte @NotNull [] causeBytes, long appliedTick, long untilTick, @NotNull Lawfulness lawfulness,
                          @NotNull OptionalInt attackerLife) {

        public Applied(@NotNull UUID attacker,
                       byte @NotNull [] causeBytes,
                       long appliedTick,
                       long untilTick,
                       @NotNull Lawfulness lawfulness,
                       @NotNull OptionalInt attackerLife) {
            this.attacker = attacker;
            this.causeBytes = causeBytes.clone();
            this.appliedTick = appliedTick;
            this.untilTick = untilTick;
            this.lawfulness = lawfulness;
            this.attackerLife = attackerLife;
        }

        /** A copy: the record keeps its own, so nothing outside it can change what it holds. */
        @Override
        public byte @NotNull [] causeBytes() {
            return causeBytes.clone();
        }

        /** Equal when they hold the same bytes, not the same array. */
        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Applied that && attacker.equals(that.attacker) && Arrays.equals(causeBytes, that.causeBytes)
                    && appliedTick == that.appliedTick && untilTick == that.untilTick && lawfulness == that.lawfulness
                    && attackerLife.equals(that.attackerLife);
        }

        @Override
        public int hashCode() {
            return Objects.hash(attacker, Arrays.hashCode(causeBytes), appliedTick, untilTick, lawfulness, attackerLife);
        }
    }

    /**
     * How long after its time has run something may still be charged. The last time it hurts them
     * can land on the tick it runs out, and the order of the two within a tick is not promised.
     */
    private static final long SLACK_TICKS = 20L;

    private final @NotNull Map<UUID, Map<Kind, Applied>> byVictim = new HashMap<>();

    /**
     * A player applied it. Replaces whoever applied that kind before: the last to set somebody
     * alight answers for the burn. The caller has already left out what somebody did to themselves
     * or to their own pet, which is {@link #ended}.
     *
     * @param begunTick     when it was begun: as it was applied, or before it, as a burn the lava they
     *                      were knocked into set was begun by the knock
     * @param tick          when it was applied, from which it lasts
     * @param durationTicks how long it lasts from {@code tick}
     */
    public void applied(@NotNull UUID victim, @NotNull Kind kind, @NotNull UUID attacker,
                        byte @NotNull [] causeBytes, long begunTick, long tick, long durationTicks, @NotNull Lawfulness lawfulness) {
        byVictim.computeIfAbsent(victim, _ -> new EnumMap<>(Kind.class))
                .put(kind, new Applied(attacker, causeBytes, begunTick, tick + durationTicks, lawfulness, OptionalInt.empty()));
    }

    /**
     * As {@link #applied}, for harm whose attacker's life is known as it is applied: a burn the lava
     * they were knocked into set is of the life of the knock, whenever that was begun.
     *
     * @param attackerLife which life of the attacker it is of
     * @param tick         when it was applied, from which it lasts
     */
    public void appliedInLife(@NotNull UUID victim, @NotNull Kind kind, @NotNull UUID attacker, byte @NotNull [] causeBytes,
                              int attackerLife, long tick, long durationTicks, @NotNull Lawfulness lawfulness) {
        byVictim.computeIfAbsent(victim, _ -> new EnumMap<>(Kind.class))
                .put(kind, new Applied(attacker, causeBytes, tick, tick + durationTicks, lawfulness, OptionalInt.of(attackerLife)));
    }

    /**
     * It ended, or something nobody answers for applied it anew: the fire went out, the effect was
     * cured, a creature set them alight. What hurts them from here is not the earlier player's.
     */
    public void ended(@NotNull UUID victim, @NotNull Kind kind) {
        Map<Kind, Applied> kinds = byVictim.get(victim);
        if (kinds != null && kinds.remove(kind) != null && kinds.isEmpty()) {
            byVictim.remove(victim);
        }
    }

    /**
     * Whether anything somebody applied to them is being followed. Asked before the damage is read
     * at all: nearly every fall, burn and hungry tick on the server is of somebody nobody harmed.
     */
    public boolean follows(@NotNull UUID victim) {
        return byVictim.containsKey(victim);
    }

    /** Whether this kind hurting them now is somebody's doing, and whose. */
    public @NotNull Optional<Applied> charge(@NotNull UUID victim, @NotNull Kind kind, long tick) {
        Map<Kind, Applied> kinds = byVictim.get(victim);
        Applied applied = kinds == null ? null : kinds.get(kind);
        if (applied == null) {
            return Optional.empty();
        }
        if (over(applied, tick)) {
            ended(victim, kind);
            return Optional.empty();
        }
        return Optional.of(applied);
    }

    /** They died or left: nothing is still theirs to be hurt by. */
    public void forget(@NotNull UUID victim) {
        byVictim.remove(victim);
    }

    private static boolean over(@NotNull Applied applied, long tick) {
        return tick > applied.untilTick() + SLACK_TICKS;
    }
}
