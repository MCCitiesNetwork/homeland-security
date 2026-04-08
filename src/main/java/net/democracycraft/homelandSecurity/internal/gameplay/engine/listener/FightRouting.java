package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Responsible for mapping incoming {@link AttackDto} into fights.
 * <p>
 * Routing rules:
 * <ul>
 *     <li>The victim of a fight is the first entity that receives damage for that fight.</li>
 *     <li>If a damaged entity is not involved in any existing fight, a new fight is created.</li>
 * </ul>
 */
final class FightRouting {

    private FightRouting() {}

    static void recordDamage(@NotNull FightManager fightManager, @NotNull AttackDto attackDto) {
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

        // Add attack BEFORE adding to manager so victimId is indexed correctly
        fight.addAttack(attackDto);
        fight.addInvolvedPlayer(victimId);

        if (attackDto instanceof AttackerAttackDto attackerDamageDto) {
            fight.addInvolvedPlayer(attackerDamageDto.getAttackerUniqueIdentifier());
        }

        // Always add/update the fight in the manager (this will re-index)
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
