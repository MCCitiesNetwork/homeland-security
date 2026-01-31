package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface MurderInvestigationFactory {

    /**
     * Extracts attacker ids from a fight.
     */
    static @NotNull Set<UUID> resolvePerpetratorIds(@NotNull FightDto fight) {
        Set<UUID> out = new HashSet<>();
        for (AttackDto attackDto : fight.getAttacks()) {
            if (attackDto instanceof AttackerAttackDto attackerDamageDto) {
                out.add(attackerDamageDto.getAttackerUniqueIdentifier());
            }
        }
        return out;
    }

    static @NotNull Corpse<?> requireCorpse(@NotNull Collection<Clue<?>> clues) {
        for (Clue<?> clue : clues) {
            if (clue instanceof Corpse<?> corpse) {
                return corpse;
            }
        }
        throw new IllegalStateException("No corpse clue was produced.");
    }

    @NotNull CompletableFuture<MurderInvestigation> create(@NotNull UUID investigationId,
                                        @NotNull Victim victim,
                                        @NotNull Location crimeLocation,
                                        @NotNull FightDto fight,
                                        @NotNull Collection<Clue<?>> clues,
                                        @NotNull Corpse<?> corpse);

    @NotNull CompletableFuture<MurderInvestigation> create(@NotNull UUID investigationId,
                                        @NotNull LivingEntity victimEntity,
                                        @NotNull Location crimeLocation,
                                        @NotNull FightDto fight,
                                        @NotNull Collection<Clue<?>> clues,
                                        @NotNull Corpse<?> corpse);

    @NotNull CompletableFuture<MurderInvestigation> create(@NotNull LivingEntity victimEntity,
                                        @NotNull Location crimeLocation,
                                        @NotNull FightDto fight,
                                        @NotNull Collection<Clue<?>> clues);
}
