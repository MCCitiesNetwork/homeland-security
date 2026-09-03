package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import java.util.function.Supplier;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.TameableCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class MurderInvestigationFactoryImp implements MurderInvestigationFactory {

    private static final InvestigationStatus DEFAULT_STATUS = InvestigationStatus.NOT_REPORTED;
    private final HomelandSecurity plugin;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    public MurderInvestigationFactoryImp(HomelandSecurity plugin) {
        this.plugin = plugin;
        this.lifecycleConfig = plugin::getInvestigationLifecycleConfig;
    }

    private @NotNull CompletableFuture<MurderInvestigation> buildInvestigation(
            @NotNull MurderVictim victim,
            @NotNull Location crimeLocation,
            @NotNull FightDto fight,
            @NotNull Collection<Clue<?>> clues,
            @NotNull Corpse<?> corpse,
            @NotNull UUID investigationId
    ) {

        UUID victimId = victim.getUniqueIdentifier();
        final Collection<MurderPerpetrator> perpetrators = buildPerpetrators(fight, crimeLocation, victimId);

        final boolean selfDefence = SelfDefenceResolver.isSelfDefence(fight, victimId, AttributionRules.from(lifecycleConfig));

        boolean isPetVictim = corpse instanceof TameableCorpse;
        UUID nameSourceId = isPetVictim
                ? ((TameableCorpse) corpse).getTameableOwnerUniqueIdentifier()
                : victimId;

        return plugin.getMojangService().getName(nameSourceId).thenCompose(name -> {
            String resolvedName = name == null ? "Unknown" : name;
            String finalName = isPetVictim ? resolvedName + "'s Pet" : resolvedName;
            Map<String, String> placeholders = Map.of("%player%", finalName);
            // No "#2" suffix: a second case for the same victim is told apart by its case
            // reference, which is unique and is what commands take.
            Component title = plugin.getClueCollector().getClueCollectorConfig().getDefaultMurderTitle(placeholders);

            CompletableFuture<MurderInvestigation> future = new CompletableFuture<>();

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                try {
                    MurderInvestigationImp investigation = new MurderInvestigationImp(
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
                    // Reported by DeathInvestigationListener once the case is fully assembled.
                    future.complete(investigation);
                } catch (Exception e) {
                    StyledLog.error(plugin.getComponentLogger(), "Investigations",
                            "Failed to create investigation: " + describe(e), e);
                    future.completeExceptionally(e);
                }
            });

            return future;
        }).exceptionally(throwable -> {
            StyledLog.error(plugin.getComponentLogger(), "Investigations",
                    "Exception during async investigation build: " + describe(throwable), throwable);
            return null;
        });
    }

    /**
     * What to say a failure was. Some of these arrive from a scheduler with no message of their
     * own, and "null" names the failure less usefully than the exception's type does.
     */
    private static @NotNull String describe(@NotNull Throwable throwable) {
        return throwable.getMessage() != null ? throwable.getMessage() : throwable.getClass().getSimpleName();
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
                victim.getUniqueIdentifier(),
                crimeLocation,
                typedCorpse,
                DeathCause.fromFight(fight, victim.getUniqueIdentifier()),
                // The exchange this death was about. Handed the whole fight, the victim's own
                // attack list described the brawl rather than the killing.
                CaseAttribution.attacksInvolving(fight, victim.getUniqueIdentifier())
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
        final UUID investigationId = corpse.getInvestigationUniqueIdentifier();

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

