package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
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
     */
    public record Contact(@NotNull UUID attacker, byte @NotNull [] causeBytes, long tick) {
    }

    private final Map<UUID, Following> byVictim = new HashMap<>();

    /**
     * A player hit, pulled or launched somebody. Replaces what was there, unless they are in the
     * air from it. Doing it to yourself is {@link #interrupted}: it is your own flight now.
     */
    public void contact(@NotNull UUID victim, @NotNull UUID attacker, byte @NotNull [] causeBytes, long tick) {
        if (victim.equals(attacker)) {
            interrupted(victim);
            return;
        }
        Following following = byVictim.get(victim);
        if (following != null && following.airborne()) {
            return;
        }
        byVictim.put(victim, new Following(new Contact(attacker, causeBytes.clone(), tick)));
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

    /**
     * Who this hazard was charged to on this tick, if it was. For whatever acts on a charge the
     * recorder has just made - the kill credit, the death - so that it cannot decide differently.
     */
    public @NotNull Optional<UUID> chargedOn(@NotNull UUID victim, @NotNull Hazard hazard, long tick) {
        Following following = byVictim.get(victim);
        if (following == null || following.chargedAt != tick || following.chargedHazard != hazard) {
            return Optional.empty();
        }
        return Optional.of(following.contact.attacker());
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

        private final Contact contact;
        private final Set<Hazard> started = EnumSet.noneOf(Hazard.class);

        private boolean lifted;
        private boolean bounced;
        private long landedAt = NEVER;
        private long chargedAt = NEVER;
        private Hazard chargedHazard;

        private static final long NEVER = -1L;

        private Following(@NotNull Contact contact) {
            this.contact = contact;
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
                if (!standing && tick - contact.tick() <= rule.startTicks()) {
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
            if (!standing && !bounced && started.isEmpty() && tick - landedAt <= rule.startTicks()) {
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
                charged = since(tick) <= rule.startTicks();
            }
            if (charged) {
                started.add(kind);
                chargedAt = tick;
                chargedHazard = hazard;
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
