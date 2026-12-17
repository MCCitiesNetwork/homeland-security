package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Whose doing a hazard is: who last knocked, pulled or launched somebody, and whether what then
 * hurt them followed closely enough to be part of it.
 * <p>
 * A fishing rod pull and a wind charge deal no damage, and a punch that sends somebody off a ledge
 * deals a punch's worth. The landing is what kills, and a landing has no attacker. So the case
 * named nobody, and the kill went to whoever had last punched them - which was not who launched
 * them.
 * <p>
 * <b>What counts.</b>
 * <ul>
 *   <li><b>A fall they were sent on.</b> They left the ground within {@link HazardRule#startTicks}
 *       of the hit, and whatever hurts them until they land is the hitter's, for as long as
 *       {@link HazardRule#maxFlightTicks}.
 *   <li><b>A hazard that starts at once.</b> On the ground - never launched, or landed - a hazard
 *       has to start hurting them within {@link HazardRule#startTicks}. Once started it is charged
 *       for {@link HazardRule#windowTicks}, so somebody knocked into lava who burns to death four
 *       seconds later was killed by whoever knocked them in.
 * </ul>
 * The short start is the point. With one flat window, somebody tapped could walk into lava a few
 * seconds later and have the other player charged with murder.
 * <p>
 * <b>Which way they were sent.</b> Time alone cannot tell somebody knocked into lava from somebody
 * hit beside it who then walked in. So where the server said which way a hit sent them
 * ({@link #pushed}), a hazard on the ground is not charged when they have since gone the other way:
 * back past where they stood, against the push. The same for leaving the ground. It only ever
 * clears - a hit with no direction known is judged on time, as before - and a fall they were
 * already sent on is not judged by where it lands.
 * <p>
 * <b>A fall belongs to whoever started it.</b> A hit on somebody already in the air is recorded as
 * that player's own damage and changes nothing here. Otherwise a tap for half a heart on the way
 * down took the killing from whoever threw them off the cliff.
 * <p>
 * Holds no attacks. The fight is the record, and this is told of each hit by the same listener, in
 * the same call, that writes it there. What it adds is the tick - an attack's timestamp resolves to
 * a whole second - and where they were standing afterwards, which no attack knows.
 * <p>
 * Main thread only.
 */
public final class HazardBlame {

    /**
     * The last thing a player did to somebody.
     *
     * @param attacker   who did it
     * @param causeBytes what they did it with, as an attack stores a weapon; empty for bare hands
     * @param tick       when
     * @param lawfulness why it was no crime as it landed, inside a duel say, or that it was one. What it sends them
     *                   into is judged as it was, whatever has changed by the time they land
     * @param attackerLife which life of the attacker the hit that moved them is of: an arrow loosed, TNT
     *                   lit before they died is of the life that ended, and so is what it sends them
     *                   into, as of the same life by construction
     */
    public record Contact(@NotNull UUID attacker, byte @NotNull [] causeBytes, long tick, @NotNull Lawfulness lawfulness, int attackerLife) {

        public Contact(@NotNull UUID attacker, byte @NotNull [] causeBytes, long tick, @NotNull Lawfulness lawfulness, int attackerLife) {
            this.attacker = attacker;
            this.causeBytes = causeBytes.clone();
            this.tick = tick;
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
            return other instanceof Contact that && attacker.equals(that.attacker) && Arrays.equals(causeBytes, that.causeBytes)
                    && tick == that.tick && lawfulness == that.lawfulness && attackerLife == that.attackerLife;
        }

        @Override
        public int hashCode() {
            return Objects.hash(attacker, Arrays.hashCode(causeBytes), tick, lawfulness, attackerLife);
        }
    }

    private final @NotNull Map<UUID, Following> byVictim = new HashMap<>();

    /**
     * A player hit, pulled or launched somebody. Replaces what was there, unless they are in the
     * air from it. Doing it to yourself is {@link #interrupted}: it is your own flight now.
     *
     * @param lawfulness   why it was no crime as it landed, or that it was one
     * @param attackerLife which life of the attacker the hit that moved them is of
     */
    public void contact(@NotNull UUID victim, @NotNull UUID attacker, byte @NotNull [] causeBytes, long tick, @NotNull Lawfulness lawfulness,
                        int attackerLife) {
        if (victim.equals(attacker)) {
            interrupted(victim);
            return;
        }
        Following following = byVictim.get(victim);
        if (following != null && following.airborne()) {
            return;
        }
        byVictim.put(victim, new Following(new Contact(attacker, causeBytes, tick, lawfulness, attackerLife)));
    }

    /**
     * Which way the contact of this tick sent them, flat along the ground: the knockback of a hit or
     * a blast, the pull of a rod. Told after {@link #contact}, on the same tick; several add up. A
     * push that belongs to no contact of this tick is dropped.
     *
     * @param fromX where they stood as it sent them
     * @param pushX the push, in any unit: only its direction is read
     */
    public void pushed(@NotNull UUID victim, long tick, double fromX, double fromZ, double pushX, double pushZ) {
        Following following = byVictim.get(victim);
        if (following != null && following.contact.tick() == tick) {
            following.pushed(fromX, fromZ, pushX, pushZ);
        }
    }

    /** Where they are now. Told before {@link #observe} and {@link #charge}, which read it. */
    public void seenAt(@NotNull UUID victim, double x, double z) {
        Following following = byVictim.get(victim);
        if (following != null) {
            following.seenAt(x, z);
        }
    }

    /**
     * Something that was not another player moved them or hurt them: a creature's hit, their own
     * wind charge, an ender pearl. What happens next is not the doing of whoever hit them before.
     */
    public void interrupted(@NotNull UUID victim) {
        byVictim.remove(victim);
    }

    /**
     * Where they are this tick. Dropped here once nothing could still be charged.
     *
     * @param standing whether they are on something that ends a fall: the ground, water, lava, a
     *                 ladder
     */
    public void observe(@NotNull UUID victim, boolean standing, long tick, @NotNull HazardRule rule) {
        Following following = byVictim.get(victim);
        if (following == null) {
            return;
        }
        following.observe(standing, tick, rule);
        if (following.over(tick, rule)) {
            byVictim.remove(victim);
        }
    }

    /**
     * Whether this hazard hurting them now is somebody's doing, and whose. Asked once for each
     * time it hurts them, because asking is what records that the hazard has started.
     */
    public @NotNull Optional<Contact> charge(@NotNull UUID victim, @NotNull Hazard hazard, long tick, @NotNull HazardRule rule) {
        Following following = byVictim.get(victim);
        if (following == null || !rule.enabled()) {
            return Optional.empty();
        }
        if (!following.charges(hazard, tick, rule)) {
            return Optional.empty();
        }
        return Optional.of(following.contact);
    }

    /** Stops following somebody who is gone: dead, logged out, unloaded. */
    public void forget(@NotNull UUID victim) {
        byVictim.remove(victim);
    }

    /** Everyone being followed, for the tick task to look at. A copy, safe to walk while removing. */
    public @NotNull Set<UUID> followed() {
        return Set.copyOf(byVictim.keySet());
    }

    /**
     * Lava and fire are one thing here. Somebody knocked into lava climbs out burning, and the
     * burning is the lava's doing, not a new hazard that arrived too late to count.
     */
    private static @NotNull Hazard kind(@NotNull Hazard hazard) {
        return hazard == Hazard.LAVA ? Hazard.FIRE : hazard;
    }

    private static final class Following {

        private final @NotNull Contact contact;
        private final @NotNull Set<Hazard> started = EnumSet.noneOf(Hazard.class);

        /** A push weaker than this along the ground has no direction to speak of: a blast from below. */
        private static final double LEAST_PUSH = 0.08D;

        /** Moving less than this far from where they stood says nothing about which way they went. */
        private static final double LEAST_MOVE_BLOCKS = 0.5D;

        private boolean pushKnown;
        private double fromX;
        private double fromZ;
        private double pushX;
        private double pushZ;

        private boolean seen;
        private double x;
        private double z;

        private boolean lifted;
        private boolean bounced;
        private long landedAt = NEVER;

        private static final long NEVER = -1L;

        private Following(@NotNull Contact contact) {
            this.contact = contact;
        }

        private void pushed(double fromX, double fromZ, double pushX, double pushZ) {
            if (!pushKnown) {
                this.fromX = fromX;
                this.fromZ = fromZ;
                pushKnown = true;
            }
            this.pushX += pushX;
            this.pushZ += pushZ;
        }

        private void seenAt(double x, double z) {
            this.x = x;
            this.z = z;
            seen = true;
        }

        /**
         * Whether they have gone the other way from the one they were sent: they are behind where
         * they stood, measured along the push. False whenever that cannot be said.
         */
        private boolean wentAgainstThePush() {
            if (!pushKnown || !seen || pushX * pushX + pushZ * pushZ < LEAST_PUSH * LEAST_PUSH) {
                return false;
            }
            double movedX = x - fromX;
            double movedZ = z - fromZ;
            if (movedX * movedX + movedZ * movedZ < LEAST_MOVE_BLOCKS * LEAST_MOVE_BLOCKS) {
                return false;
            }
            return movedX * pushX + movedZ * pushZ < 0.0D;
        }

        private boolean airborne() {
            return lifted && landedAt == NEVER;
        }

        /** The hit, or the landing if it sent them flying. */
        private long since(long tick) {
            return tick - (landedAt == NEVER ? contact.tick() : landedAt);
        }

        private void observe(boolean standing, long tick, @NotNull HazardRule rule) {
            if (!lifted) {
                // Only soon after the hit. Somebody who jumps off a cliff three seconds after being
                // punched was not sent on that fall by the punch. The server learns where a player
                // is from their client, a round trip late, which is why it is not the next tick.
                if (!standing && tick - contact.tick() <= rule.startTicks() && !wentAgainstThePush()) {
                    lifted = true;
                }
                return;
            }
            if (landedAt == NEVER) {
                if (standing) {
                    landedAt = tick;
                }
                return;
            }
            // Thrown onto the lip of a ledge and straight off it again is one fall. Once, so that
            // hopping all the way to a cliff does not keep a punch alive.
            if (!standing && !bounced && started.isEmpty() && tick - landedAt <= rule.startTicks()
                    && !wentAgainstThePush()) {
                bounced = true;
                landedAt = NEVER;
            }
        }

        private boolean charges(@NotNull Hazard hazard, long tick, @NotNull HazardRule rule) {
            Hazard kind = kind(hazard);
            boolean charged;
            if (airborne()) {
                charged = tick - contact.tick() <= rule.maxFlightTicks();
            } else if (started.contains(kind)) {
                charged = since(tick) <= rule.windowTicks();
            } else {
                // A landing is not judged by where it is: they were sent into the air, and that is
                // already settled. Anything else has to be where the push put them.
                charged = since(tick) <= rule.startTicks() && (kind == Hazard.FALL || !wentAgainstThePush());
            }
            if (charged) {
                started.add(kind);
            }
            return charged;
        }

        private boolean over(long tick, @NotNull HazardRule rule) {
            if (!rule.enabled()) {
                return true;
            }
            if (airborne()) {
                return tick - contact.tick() > rule.maxFlightTicks();
            }
            return since(tick) > (started.isEmpty() ? rule.startTicks() : rule.windowTicks());
        }
    }
}
