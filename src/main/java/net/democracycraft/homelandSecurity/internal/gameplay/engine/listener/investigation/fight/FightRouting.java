package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Responsible for mapping incoming {@link AttackDto} into fights.
 * <p>
 * Routing rules:
 * <ul>
 *     <li>The victim of a fight is the first entity that receives damage for that fight.</li>
 *     <li>A hit joins an open fight only if one of the two people is already in it <em>and</em> it
 *         is happening where that fight is happening.</li>
 *     <li>If a damaged entity is not involved in any nearby existing fight, a new fight is created.</li>
 * </ul>
 *
 * <h2>Why proximity is part of the rule</h2>
 * Participation alone is transitive, and it does not decay. A brawls with B; B travels across the
 * map and is hit by C, so C joins A's fight; C then kills D, so D's murder is investigated as part
 * of A's brawl - and everyone who ever swung in it is a suspect. That is not hypothetical: it put
 * an hour of unrelated fighting two thousand blocks away into one murder case and got four
 * bystanders wanted for it. A fight still follows the people in it, because each hit only has to be
 * near the previous one, but it can no longer jump across the world on a shared name.
 */
public final class FightRouting {

    /** Used while the lifecycle config is not loaded yet; mirrors its own default. */
    private static final long DEFAULT_INACTIVITY_WINDOW_MILLIS = TimeUnit.SECONDS.toMillis(120);

    /** Used while the lifecycle config is not loaded yet; mirrors its own default. */
    private static final double DEFAULT_MAX_JOIN_DISTANCE_BLOCKS = 100.0D;

    private FightRouting() {}

    /**
     * @param firstExchanges told when this attack is the first blow between its two players
     */
    public static void recordDamage(
            @NotNull FightManager fightManager,
            @NotNull AttackDto attackDto,
            @NotNull FirstExchangeObserver firstExchanges) {
        Objects.requireNonNull(fightManager, "fightManager");
        Objects.requireNonNull(attackDto, "damageDto");
        Objects.requireNonNull(firstExchanges, "firstExchanges");

        UUID victimId = attackDto.getVictimUniqueIdentifier();

        // A hazard is the end of something the fight already holds - the landing after a launch -
        // and it lands wherever that threw them. Held to the distance limit, a long fall opened a
        // fight of its own at the bottom, holding the landing and nothing that led to it.
        LocationDto where = attackDto instanceof HazardAttackDto ? null : attackDto.getLocation();

        FightDtoImp fight = findOpenFightForParticipant(fightManager, victimId, where);

        if (fight == null && attackDto instanceof AttackerAttackDto attackerDamageDto) {
            fight = findOpenFightForParticipant(fightManager, attackerDamageDto.getAttackerUniqueIdentifier(), where);
        }

        if (fight == null) {
            fight = FightDtoImp.start(attackDto.getTimestamp(), UUID.randomUUID());
        }

        UUID attackerId = attackDto instanceof AttackerAttackDto attackerDamageDto
                ? attackerDamageDto.getAttackerUniqueIdentifier()
                : null;

        // Checked against the fight as it stood before this attack: this is the hit or shot that
        // makes the pair's exchange, not one already counted by it. A miss counts too - firing on
        // somebody starts something with them whether or not it connects, the same reasoning
        // SelfDefenceResolver applies to who struck first.
        boolean firstExchange = attackerId != null
                && !attackerId.equals(victimId)
                && !fight.hasExchanged(attackerId, victimId);

        // Add attack before adding to manager so victimId is indexed correctly
        fight.addAttack(attackDto);
        fight.addInvolvedPlayer(victimId);

        if (attackerId != null) {
            fight.addInvolvedPlayer(attackerId);
        }

        // Always add/update the fight in the manager (this will re-index)
        fightManager.addFight(fight);

        if (firstExchange) {
            firstExchanges.onFirstExchange(attackerId, victimId, attackDto, fight);
        }
    }

    public static @NotNull FightDto closeOrCreateFallbackFight(@NotNull FightManager fightManager, @NotNull UUID victimId) {
        // Same selection as routing an attack, so the fight a death closes is the fight the killing
        // blow was just filed into. Unbounded by location deliberately: that blow put the fight
        // wherever the death is, so there is nothing to be far from.
        FightDtoImp found = liveliest(fightManager, fightManager.getFightsByVictim(victimId), null);

        if (found != null) {
            found.setFightEnd(TimestampDto.now());
            fightManager.removeFight(found);
            return found;
        }

        TimestampDto now = TimestampDto.now();
        FightDtoImp fallback = FightDtoImp.start(now, UUID.randomUUID());
        fallback.setFightEnd(now);
        return fallback;
    }

    /**
     * The fight this participant is presently in, wherever it is being fought. For asking whether
     * somebody is in combat at all; routing an attack uses the location-bounded overload.
     */
    public static @Nullable FightDtoImp findOpenFightForParticipant(@NotNull FightManager fightManager, @NotNull UUID participant) {
        return findOpenFightForParticipant(fightManager, participant, null);
    }

    /**
     * The fight this participant is presently in, provided it is being fought within range of
     * {@code near}. A null location asks without that restriction.
     */
    public static @Nullable FightDtoImp findOpenFightForParticipant(
            @NotNull FightManager fightManager,
            @NotNull UUID participant,
            @Nullable LocationDto near) {

        Set<FightDto> candidates = new LinkedHashSet<>(fightManager.getFightsByVictim(participant));
        candidates.addAll(fightManager.getFightsByAttacker(participant));

        for (FightDto fightDto : fightManager.getFights()) {
            if (fightDto.getInvolvedPlayers().contains(participant)) {
                candidates.add(fightDto);
            }
        }

        return liveliest(fightManager, candidates, near);
    }

    /**
     * Picks the fight with the most recent hit among the candidates, evicting the ones that have
     * gone quiet for longer than the configured window.
     * <p>
     * The eviction is the point, not housekeeping: a fight only ever leaves the manager when one of
     * its participants dies, so one that ended with everybody alive stays open forever. Every later
     * attack by anyone who was in it - including damage they take from a fall or a mob, which is
     * recorded as a fight too - is then routed into that same stale fight, and the murder that
     * eventually happens is filed under whoever was hit first in it, hours earlier.
     * <p>
     * A candidate too far from {@code near} is skipped rather than evicted: it is a live fight
     * somewhere else, and this attack simply is not part of it.
     */
    private static @Nullable FightDtoImp liveliest(
            @NotNull FightManager fightManager,
            @NotNull Collection<FightDto> candidates,
            @Nullable LocationDto near) {
        long now = System.currentTimeMillis();
        long window = inactivityWindowMillis();

        FightDtoImp liveliest = null;
        long liveliestActivity = Long.MIN_VALUE;

        for (FightDto candidate : candidates) {
            if (!(candidate instanceof FightDtoImp imp)) {
                continue;
            }

            long lastActivity = lastActivityMillis(imp);
            if (now - lastActivity > window) {
                fightManager.removeFight(imp);
                continue;
            }

            if (near != null && !isWithinRange(imp, near)) {
                continue;
            }

            if (lastActivity > liveliestActivity) {
                liveliest = imp;
                liveliestActivity = lastActivity;
            }
        }

        return liveliest;
    }

    /**
     * Whether a fight is close enough to an incoming attack to be the same fight.
     * <p>
     * Measured from the fight's most recent hit rather than from where it started, so a running
     * battle stays one fight for as long as it keeps moving in steps: each hit only has to be near
     * the one before it. A fight that has not landed a hit yet has no place to be far from, and is
     * always in range.
     */
    private static boolean isWithinRange(@NotNull FightDtoImp fight, @NotNull LocationDto near) {
        LocationDto last = fight.getLastAttackLocation();
        if (last == null) {
            return true;
        }

        // Never the same fight across a world border, whatever the radius is set to.
        if (!last.world().equals(near.world())) {
            return false;
        }

        double maxDistance = maxJoinDistanceBlocks();
        if (maxDistance <= 0) {
            return true;
        }

        double dx = last.x() - near.x();
        double dy = last.y() - near.y();
        double dz = last.z() - near.z();

        return (dx * dx) + (dy * dy) + (dz * dz) <= maxDistance * maxDistance;
    }

    /**
     * When this fight last saw a hit, from the fight's own wall-clock stamp.
     * <p>
     * Deliberately not derived from the attack timestamps: {@code TimestampDto} captures local
     * wall-clock fields and {@code toEpochMilliUtc} reads them as UTC, so on a non-UTC server that
     * epoch is off by the zone offset. Comparing it against {@code System.currentTimeMillis()} made
     * every fight look hours idle, so each hit evicted the previous fight and every murder resolved
     * to an empty fallback - the weapon evidence vanished. One clock stamps, the same clock reads.
     */
    private static long lastActivityMillis(@NotNull FightDtoImp fight) {
        return fight.getLastActivityAtEpochMs();
    }

    /**
     * Reads the inactivity window from config, falling back to the default while configs are still
     * loading - routing must never depend on startup order.
     */
    private static long inactivityWindowMillis() {
        try {
            return TimeUnit.SECONDS.toMillis(
                    HomelandSecurity.getInstance().getInvestigationLifecycleConfig().fightInactivityTimeoutSeconds());
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return DEFAULT_INACTIVITY_WINDOW_MILLIS;
        }
    }

    /**
     * Reads how far a hit may be from a fight and still belong to it, with the same startup-order
     * fallback as the inactivity window.
     */
    private static double maxJoinDistanceBlocks() {
        try {
            return HomelandSecurity.getInstance().getInvestigationLifecycleConfig().fightMaxDistanceBlocks();
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return DEFAULT_MAX_JOIN_DISTANCE_BLOCKS;
        }
    }
}
