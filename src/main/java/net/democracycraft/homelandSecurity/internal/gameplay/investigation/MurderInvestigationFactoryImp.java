package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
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

    public MurderInvestigationFactoryImp(HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    private @NotNull CompletableFuture<MurderInvestigation> buildInvestigation(@NotNull MurderVictim victim,
                                                          @NotNull Location crimeLocation,
                                                          @NotNull FightDto fight,
                                                          @NotNull Collection<Clue<?>> clues,
                                                          @NotNull Corpse<?> corpse,
                                                            @NotNull UUID investigationId) {

        UUID victimId = victim.getUniqueIdentifier();
        final Collection<MurderPerpetrator> perpetrators = buildPerpetrators(fight, crimeLocation, victimId);

        final boolean selfDefence = SelfDefenceResolver.isSelfDefence(fight, victimId);

        plugin.getLogger().info("[MurderInvestigationFactory] Building investigation for victim=" + victimId);
        plugin.getLogger().info("[MurderInvestigationFactory] MojangService=" + plugin.getMojangService());

        return plugin.getMojangService().getName(victimId).thenCompose(name -> {
            plugin.getLogger().info("[MurderInvestigationFactory] Got name from MojangService: " + name);
            String finalName = name == null ? "Unknown" : name;
            Map<String, String> placeholders = Map.of("%player%", finalName);
            Component baseTitle = plugin.getClueCollector().getClueCollectorConfig().getDefaultMurderTitle(placeholders);

            // Add investigation number suffix if victim has multiple investigations
            int existingCount = plugin.getInvestigationManager()
                    .getInvestigationsByVictimUniqueIdentifier(victimId).size();
            Component title = existingCount > 0
                    ? baseTitle.append(Component.text(" #" + (existingCount + 1)))
                    : baseTitle;

            plugin.getLogger().info("[MurderInvestigationFactory] Title=" + title);

            CompletableFuture<MurderInvestigation> future = new CompletableFuture<>();

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                try {
                    plugin.getLogger().info("[MurderInvestigationFactory] Creating MurderInvestigationImp...");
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
                    plugin.getLogger().info("[MurderInvestigationFactory] Investigation created successfully!");
                    future.complete(investigation);
                } catch (Exception e) {
                    plugin.getLogger().severe("[MurderInvestigationFactory] Exception creating investigation: " + e.getMessage());
                    e.printStackTrace();
                    future.completeExceptionally(e);
                }
            });

            return future;
        }).exceptionally(throwable -> {
            plugin.getLogger().severe("[MurderInvestigationFactory] Exception in thenCompose: " + throwable.getMessage());
            throwable.printStackTrace();
            return null;
        });
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(@NotNull UUID investigationId,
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

        MurderVictim murderVictim = (victim instanceof MurderVictim murderVictim1)
                ? murderVictim1
                : new MurderVictimImp(
                victim.getUniqueIdentifier(),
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
                investigationId
        );
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(@NotNull UUID investigationId,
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

        return getMurderInvestigation(victimEntity, crimeLocation, fight, clues, corpse, investigationId);
    }

    @Override
    public @NotNull CompletableFuture<MurderInvestigation> create(@NotNull LivingEntity victimEntity,
                                               @NotNull Location crimeLocation,
                                               @NotNull FightDto fight,
                                               @NotNull Collection<Clue<?>> clues) {
        Objects.requireNonNull(victimEntity, "victimEntity");
        Objects.requireNonNull(crimeLocation, "crimeLocation");
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(clues, "clues");

        final Corpse<?> corpse = requireCorpse(clues);
        final UUID investigationId = corpse.getInvestigationUniqueIdentifier();

        return getMurderInvestigation(victimEntity, crimeLocation, fight, clues, corpse, investigationId);
    }

    @NotNull
    private CompletableFuture<MurderInvestigation> getMurderInvestigation(@NotNull LivingEntity victimEntity, @NotNull Location crimeLocation, @NotNull FightDto fight, @NotNull Collection<Clue<?>> clues, Corpse<?> corpse, UUID investigationId) {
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
                investigationId
        );
    }

    private @NotNull @Unmodifiable Collection<MurderPerpetrator> buildPerpetrators(@NotNull FightDto fight,
                                                                                   @NotNull Location crimeLocation,
                                                                                   @NotNull UUID victimId) {
        return MurderInvestigationFactory.resolvePerpetratorIds(fight).stream()
                .filter(id -> !id.equals(victimId))
                .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, List.copyOf(fight.getAttacks())))
                .toList();
    }


    private @NotNull Corpse<?> requireCorpse(@NotNull Collection<Clue<?>> clues) {
        return MurderInvestigationFactory.requireCorpse(clues);
    }
}

