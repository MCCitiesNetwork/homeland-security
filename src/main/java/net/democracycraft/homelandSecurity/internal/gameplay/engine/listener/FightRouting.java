package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerDamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Responsible for mapping incoming {@link DamageDto} into fights.
 * <p>
 * Routing rules:
 * <ul>
 *     <li>The victim of a fight is the first entity that receives damage for that fight.</li>
 *     <li>If a damaged entity is not involved in any existing fight, a new fight is created.</li>
 * </ul>
 */
final class FightRouting {

    private FightRouting() {}

    static void recordDamage(@NotNull FightManager fightManager, @NotNull DamageDto damageDto) {
        Objects.requireNonNull(fightManager, "fightManager");
        Objects.requireNonNull(damageDto, "damageDto");

        UUID victimId = damageDto.getVictimUniqueIdentifier();

        FightDtoImp fight = findOpenFightForParticipant(fightManager, victimId);

        if (fight == null && damageDto instanceof AttackerDamageDto attackerDamageDto) {
            fight = findOpenFightForParticipant(fightManager, attackerDamageDto.getAttackerUniqueIdentifier());
        }

        if (fight == null) {
            fight = FightDtoImp.start(damageDto.getTimestamp(), UUID.randomUUID());
            fightManager.addFight(fight);
        }

        fight.addAttack(damageDto);
        fight.addInvolvedPlayer(victimId);

        if (damageDto instanceof AttackerDamageDto attackerDamageDto) {
            fight.addInvolvedPlayer(attackerDamageDto.getAttackerUniqueIdentifier());
        }
        fightManager.addFight(fight);
    }

    static @NotNull FightDto closeOrCreateFallbackFight(@NotNull FightManager fightManager, @NotNull UUID victimId) {
        Collection<FightDto> fights = fightManager.getFightsByVictim(victimId);
        FightDto found = fights.isEmpty() ? null : fights.iterator().next();

        if (found instanceof FightDtoImp imp) {
            imp.setFightEnd(TimestampDto.now());
            fightManager.removeFight(imp);
            return imp;
        }

        TimestampDto now = TimestampDto.now();
        FightDtoImp fallback = FightDtoImp.start(now, UUID.randomUUID());
        fallback.setFightEnd(now);
        return fallback;
    }

    private static @Nullable FightDtoImp findOpenFightForParticipant(@NotNull FightManager fightManager, @NotNull UUID participant) {
        for (FightDto fightDto : fightManager.getFightsByVictim(participant)) {
            if (fightDto instanceof FightDtoImp imp) return imp;
        }
        for (FightDto f : fightManager.getFightsByAttacker(participant)) {
            if (f instanceof FightDtoImp imp) return imp;
        }

        for (FightDto fightDto : fightManager.getFights()) {
            if (!(fightDto instanceof FightDtoImp imp)) continue;
            if (imp.getInvolvedPlayers().contains(participant)) return imp;
        }

        return null;
    }
}
