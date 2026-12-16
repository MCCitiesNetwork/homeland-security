package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueCollector;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import com.minecraftcitiesnetwork.homelandsecurity.role.perpetrator.MurderPerpetratorImp;
import com.minecraftcitiesnetwork.homelandsecurity.role.victim.MurderVictimImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;

public class MurderInvestigationFactoryImp implements MurderInvestigationFactory {

    private static final @NotNull InvestigationStatus DEFAULT_STATUS = InvestigationStatus.NOT_REPORTED;
    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig;
    private final @NotNull Supplier<ClueCollector> clueCollector;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;

    public MurderInvestigationFactoryImp(@NotNull Plugin plugin, @NotNull Logger logger,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig,
            @NotNull Supplier<ClueCollector> clueCollector) {
        this.plugin = plugin;
        this.logger = logger;
        this.investigationLifecycleConfig = investigationLifecycleConfig;
        this.clueCollector = clueCollector;
        this.lifecycleConfig = investigationLifecycleConfig;
    }

    private @NotNull CompletableFuture<MurderInvestigation> buildInvestigation(
            @NotNull MurderVictim victim,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse,
            @NotNull UUID investigationId
    ) {

        UUID victimId = victim.uniqueIdentifier();
        final Collection<MurderPerpetrator> perpetrators = buildPerpetrators(fight, crimeLocation, victimId);

        final boolean selfDefence = SelfDefenceResolver.isSelfDefence(fight, victimId, AttributionRules.from(lifecycleConfig));

        boolean isPetVictim = corpse instanceof TameableCorpse;
        UUID nameSourceId = isPetVictim
                ? ((TameableCorpse) corpse).tameableOwnerUniqueIdentifier()
                : victimId;

        // Built on the main thread: the case touches the world, and the name is read from it.
        return CompletableFuture.<MurderInvestigation>supplyAsync(() -> {
            // The victim, or a pet's owner, was on this server, so it knows them by name.
            String resolvedName = PlayerNames.displayName(nameSourceId);
            String finalName = isPetVictim ? resolvedName + "'s Pet" : resolvedName;
            // No "#2" suffix: a second case for the same victim is told apart by its case
            // reference, which is unique and is what commands take.
            Component title = clueCollector.get().clueCollectorConfig()
                    .getDefaultMurderTitle(Map.of("%player%", finalName));

            // Reported by DeathInvestigationListener once the case is fully assembled.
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
        }, plugin.getServer().getScheduler().getMainThreadExecutor(plugin)).exceptionally(throwable -> {
            Throwable cause = Failures.unwrap(throwable);
            StyledLog.error(logger, "Investigations",
                    "Failed to create investigation", cause);
            return null;
        });
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull UUID investigationId,
            @NotNull Victim victim,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse
    ) {
        Objects.requireNonNull(victim, "victim");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");
        Objects.requireNonNull(corpse, "corpse");

        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        MurderVictim murderVictim = (victim instanceof MurderVictim murderVictim1)
                ? murderVictim1
                : new MurderVictimImp(
                victim.uniqueIdentifier(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight, victim.uniqueIdentifier()),
                // The exchange this death was about. Handed the whole fight, the victim's own
                // attack list described the brawl rather than the killing.
                CaseAttribution.attacksInvolving(fight, victim.uniqueIdentifier())
        );

        return buildInvestigation(
                murderVictim,
                crimeLocation,
                fight,
                clues,
                corpse,
                investigationId
        );
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull UUID investigationId,
            @NotNull LivingEntity victimEntity,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse
    ) {
        Objects.requireNonNull(victimEntity, "victimEntity");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");
        Objects.requireNonNull(corpse, "corpse");

        return getMurderInvestigation(victimEntity, crimeLocation, fight, clues, corpse, investigationId);
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(
            @NotNull LivingEntity victimEntity,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues
    ) {
        Objects.requireNonNull(victimEntity, "victimEntity");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");

        final Corpse<?> corpse = requireCorpse(clues);
        final UUID investigationId = corpse.investigationUniqueIdentifier();

        return getMurderInvestigation(victimEntity, crimeLocation, fight, clues, corpse, investigationId);
    }

    @NotNull
    private CompletableFuture<MurderInvestigation> getMurderInvestigation(
            @NotNull LivingEntity victimEntity,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse,
            @NotNull UUID investigationId) {
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        MurderVictim victim = new MurderVictimImp(
                victimEntity.getUniqueId(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight, victimEntity.getUniqueId()),
                CaseAttribution.attacksInvolving(fight, victimEntity.getUniqueId())
        );

        return buildInvestigation(
                victim,
                crimeLocation,
                fight,
                clues,
                corpse,
                investigationId
        );
    }

    private @NotNull @Unmodifiable Collection<MurderPerpetrator> buildPerpetrators(
            @NotNull FightDto fight,
            @NotNull Location crimeLocation,
            @NotNull UUID victimId
    ) {
        // The hits on the deceased, not the whole fight: these are what a suspect screen counts and
        // reads a weapon off, and the case is about this death and no other.
        var rule = AttributionRules.from(lifecycleConfig);
        List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(fight, victimId, rule);

        return CaseAttribution.resolvePerpetratorIds(attacksOnVictim, victimId, rule).stream()
                .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, attacksOnVictim))
                .toList();
    }


    private @NotNull Corpse<?> requireCorpse(@NotNull Collection<Clue<?>> clues) {
        return MurderInvestigationFactory.requireCorpse(clues);
    }
}

