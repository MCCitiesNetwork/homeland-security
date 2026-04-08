package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.MurderInvestigationDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the murder-specific subtype row from the {@code murder-investigations} table.
 */
public final class MurderSubtypeModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        // First check if murder subtype already exists to avoid duplicate key error
        return databaseBootstrap.getMurderInvestigationDaoRepository()
                .loadAsync(dto.uniqueIdentifier())
                .thenCompose(existing -> {
                    if (existing.isPresent()) {
                        // Murder subtype already saved, skip insert
                        return CompletableFuture.completedFuture(null);
                    }

                    MurderInvestigationDaoImpl entity = MurderInvestigationDaoImpl.builder()
                            .investigationUniqueIdentifier(dto.uniqueIdentifier())
                            .selfDefence(dto.selfDefence())
                            .corpseClueInvestigationUniqueIdentifier(dto.uniqueIdentifier()) // Corpse clue shares investigation UUID
                            .deathCause(dto.deathCause().name())
                            .build();

                    return databaseBootstrap.getMurderInvestigationDaoRepository()
                            .saveAsync(entity)
                            .thenApply(ignored -> null);
                });
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        // Load murder subtypes for all known investigation UUIDs
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            CompletableFuture<Void> future = databaseBootstrap.getMurderInvestigationDaoRepository()
                    .loadAsync(investigationId)
                    .thenAccept(optionalDao -> {
                        optionalDao.ifPresent(dao -> {
                            MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                            if (builder != null) {
                                builder.selfDefence(dao.isSelfDefence())
                                       .deathCauseFromString(dao.getDeathCause());
                            }
                        });
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull String getModuleName() {
        return "MurderSubtype";
    }
}

