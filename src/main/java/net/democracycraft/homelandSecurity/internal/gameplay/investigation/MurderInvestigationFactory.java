package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerDamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ClueCollector;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import net.kyori.adventure.text.Component;

import java.util.*;

/**
 * Factory for building {@link MurderInvestigation} instances from collected combat/clue data.
 */
public final class MurderInvestigationFactory {

    private static final InvestigationStatus DEFAULT_STATUS = InvestigationStatus.NOT_REPORTED;

    private MurderInvestigationFactory() {
    }

    private static @NotNull MurderInvestigation buildInvestigation(@NotNull MurderVictim victim,
                                                                   @NotNull Location crimeLocation,
                                                                   @NotNull FightDto fight,
                                                                   @NotNull Collection<Clue<?>> clues,
                                                                   @NotNull Corpse<?> corpse,
                                                                   @NotNull UUID victimId,
                                                                   @NotNull UUID investigationId) {
        final Collection<MurderPerpetrator> perpetrators = buildPerpetrators(fight, crimeLocation, victimId);

        final Component title = ClueCollector.defaultInvestigationTitle();
        final boolean selfDefence = SelfDefenceResolver.isSelfDefence(fight, victimId);

        return new MurderInvestigationImp(
                investigationId,
                victim,
                perpetrators,
                crimeLocation,
                title,
                DEFAULT_STATUS,
                selfDefence,
                clues,
                corpse,
                fight
        );
    }

    public static @NotNull MurderInvestigation create(@NotNull UUID investigationId,
                                                      @NotNull Victim victim,
                                                      @NotNull Location crimeLocation,
                                                      @NotNull FightDto fight,
                                                      @NotNull Collection<Clue<?>> clues,
                                                      @NotNull Corpse<?> corpse) {
        Objects.requireNonNull(victim, "victim");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");
        Objects.requireNonNull(corpse, "corpse");

        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        // Bridge Victim -> MurderVictim with best available data.
        MurderVictim murderVictim = (victim instanceof MurderVictim mv)
                ? mv
                : new MurderVictimImp(
                victim.uniqueIdentifier(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight),
                List.copyOf(fight.getAttacks())
        );

        return buildInvestigation(
                murderVictim,
                crimeLocation,
                fight,
                clues,
                corpse,
                victim.uniqueIdentifier(),
                investigationId
        );
    }

    public static @NotNull MurderInvestigation create(@NotNull UUID investigationId,
                                                      @NotNull LivingEntity victimEntity,
                                                      @NotNull Location crimeLocation,
                                                      @NotNull FightDto fight,
                                                      @NotNull Collection<Clue<?>> clues,
                                                      @NotNull Corpse<?> corpse) {
        Objects.requireNonNull(victimEntity, "victimEntity");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");
        Objects.requireNonNull(corpse, "corpse");

        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        MurderVictim victim = new MurderVictimImp(
                victimEntity.getUniqueId(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight),
                List.copyOf(fight.getAttacks())
        );

        return buildInvestigation(
                victim,
                crimeLocation,
                fight,
                clues,
                corpse,
                victimEntity.getUniqueId(),
                investigationId
        );
    }

    public static @NotNull MurderInvestigation create(@NotNull LivingEntity victimEntity,
                                                      @NotNull Location crimeLocation,
                                                      @NotNull FightDto fight,
                                                      @NotNull Collection<Clue<?>> clues) {
        Objects.requireNonNull(victimEntity, "victimEntity");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");

        final Corpse<?> corpse = requireCorpse(clues);
        final UUID investigationId = corpse.getInvestigationUniqueIdentifier();

        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        MurderVictim victim = new MurderVictimImp(
                victimEntity.getUniqueId(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight),
                List.copyOf(fight.getAttacks())
        );

        return buildInvestigation(
                victim,
                crimeLocation,
                fight,
                clues,
                corpse,
                victimEntity.getUniqueId(),
                investigationId
        );
    }

    private static @NotNull Collection<MurderPerpetrator> buildPerpetrators(@NotNull FightDto fight,
                                                                            @NotNull Location crimeLocation,
                                                                            @NotNull UUID victimId) {
        return resolvePerpetratorIds(fight).stream()
                .filter(id -> !id.equals(victimId))
                .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, List.copyOf(fight.getAttacks())))
                .toList();
    }


    public static @NotNull Corpse<?> requireCorpse(@NotNull Collection<Clue<?>> clues) {
        for (Clue<?> clue : clues) {
            if (clue instanceof Corpse<?> corpse) {
                return corpse;
            }
        }
        throw new IllegalStateException("No corpse clue was produced by the clue collector.");
    }

    /**
     * Extracts attacker ids from a fight.
     */
    public static @NotNull Set<UUID> resolvePerpetratorIds(@NotNull FightDto fight) {
        Set<UUID> out = new HashSet<>();
        for (DamageDto damageDto : fight.getAttacks()) {
            if (damageDto instanceof AttackerDamageDto attackerDamageDto) {
                out.add(attackerDamageDto.getAttackerUniqueIdentifier());
            }
        }
        return out;
    }


}
