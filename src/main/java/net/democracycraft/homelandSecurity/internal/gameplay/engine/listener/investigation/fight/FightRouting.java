package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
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
 *     <li>If a damaged entity is not involved in any existing fight, a new fight is created.</li>
 * </ul>
 */
public final class FightRouting {

    /** Used while the lifecycle config is not loaded yet; mirrors its own default. */
    private static final long DEFAULT_INACTIVITY_WINDOW_MILLIS = TimeUnit.SECONDS.toMillis(120);

    private FightRouting() {}

    public static void recordDamage(@NotNull FightManager fightManager, @NotNull AttackDto attackDto) {
        Objects.requireNonNull(fightManager, "fightManager");
        Objects.requireNonNull(attackDto, "damageDto");

        UUID victimId = attackDto.getVictimUniqueIdentifier();

        FightDtoImp fight = findOpenFightForParticipant(fightManager, victimId);

        if (fight == null && attackDto instanceof AttackerAttackDto attackerDamageDto) {
            fight = findOpenFightForParticipant(fightManager, attackerDamageDto.getAttackerUniqueIdentifier());
        }

        boolean isNewFight = false;
        if (fight == null) {
            fight = FightDtoImp.start(attackDto.getTimestamp(), UUID.randomUUID());
            isNewFight = true;
        }

        // Add attack before adding to manager so victimId is indexed correctly
        fight.addAttack(attackDto);
        fight.addInvolvedPlayer(victimId);

        if (attackDto instanceof AttackerAttackDto attackerDamageDto) {
            fight.addInvolvedPlayer(attackerDamageDto.getAttackerUniqueIdentifier());
        }

        // Always add/update the fight in the manager (this will re-index)
        fightManager.addFight(fight);
    }

    public static @NotNull FightDto closeOrCreateFallbackFight(@NotNull FightManager fightManager, @NotNull UUID victimId) {
        // Same selection as routing an attack, so the fight a death closes is the fight the killing
        // blow was just filed into.
        FightDtoImp found = liveliest(fightManager, fightManager.getFightsByVictim(victimId));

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

    public static @Nullable FightDtoImp findOpenFightForParticipant(@NotNull FightManager fightManager, @NotNull UUID participant) {
        Set<FightDto> candidates = new LinkedHashSet<>(fightManager.getFightsByVictim(participant));
        candidates.addAll(fightManager.getFightsByAttacker(participant));

        for (FightDto fightDto : fightManager.getFights()) {
            if (fightDto.getInvolvedPlayers().contains(participant)) {
                candidates.add(fightDto);
            }
        }

        return liveliest(fightManager, candidates);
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
     */
    private static @Nullable FightDtoImp liveliest(@NotNull FightManager fightManager, @NotNull Collection<FightDto> candidates) {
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

            if (lastActivity > liveliestActivity) {
                liveliest = imp;
                liveliestActivity = lastActivity;
            }
        }

        return liveliest;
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
                    HomelandSecurity.getInstance().getInvestigationLifecycleConfig().getFightInactivityTimeoutSeconds());
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return DEFAULT_INACTIVITY_WINDOW_MILLIS;
        }
    }
}
