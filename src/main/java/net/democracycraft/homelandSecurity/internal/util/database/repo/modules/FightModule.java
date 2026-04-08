package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FightsTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FightsTableDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the fight row from the {@code fights} table.
 */
public final class FightModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        FightDto fight = dto.fight();

        // First check if fight already exists to avoid duplicate key error
        return databaseBootstrap.getFightsTableDaoRepository()
                .findByColumnAsync("fight_unique_identifier", fight.getFightUniqueIdentifier())
                .thenCompose(existing -> {
                    if (!existing.isEmpty()) {
                        // Fight already saved, skip insert
                        return CompletableFuture.completedFuture(null);
                    }

                    FightsTableDaoImpl entity = FightsTableDaoImpl.builder()
                            .fightUniqueIdentifier(fight.getFightUniqueIdentifier())
                            .investigationUniqueIdentifier(dto.uniqueIdentifier())
                            .fightStartEpochMs(fight.getFightStart().toEpochMilliUtc())
                            .fightEndEpochMs(fight.getFightEnd().toEpochMilliUtc())
                            .build();

                    return databaseBootstrap.getFightsTableDaoRepository()
                            .saveAsync(entity)
                            .thenApply(ignored -> null);
                });
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            CompletableFuture<Void> future = databaseBootstrap.getFightsTableDaoRepository()
                    .findByInvestigationUniqueIdentifierAsync(investigationId)
                    .thenAccept(fights -> {
                        if (!fights.isEmpty()) {
                            FightsTableDao dao = fights.getFirst(); // 1:1 relationship
                            MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                            if (builder != null) {
                                builder.fightUniqueIdentifier(dao.getFightUniqueIdentifier())
                                       .fightStartEpochMs(dao.getFightStartEpochMs())
                                       .fightEndEpochMs(dao.getFightEndEpochMs());
                            }
                        }
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull String getModuleName() {
        return "Fight";
    }
}

