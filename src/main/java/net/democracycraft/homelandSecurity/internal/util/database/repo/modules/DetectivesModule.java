package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.InvestigationDetectiveDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.InvestigationDetectiveDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads detective assignments from the {@code investigation_detectives} table.
 */
public final class DetectivesModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        Collection<DetectiveDto> detectives = dto.detectives();
        if (detectives.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (DetectiveDto detective : detectives) {
            // First check if detective already exists to avoid duplicate key error
            CompletableFuture<Void> future = databaseBootstrap.getInvestigationDetectiveDaoRepository()
                    .findByInvestigationUniqueIdentifierAsync(dto.uniqueIdentifier())
                    .thenCompose(existingList -> {
                        // Check if this specific detective is already in the list
                        boolean exists = existingList.stream()
                                .anyMatch(d -> d.getDetectiveUniqueIdentifier().equals(detective.detectiveUniqueIdentifier()));

                        if (exists) {
                            // Detective already saved, skip insert
                            return CompletableFuture.completedFuture(null);
                        }

                        InvestigationDetectiveDaoImpl entity = InvestigationDetectiveDaoImpl.builder()
                                .investigationUniqueIdentifier(dto.uniqueIdentifier())
                                .detectiveUniqueIdentifier(detective.detectiveUniqueIdentifier())
                                .progress(detective.progress())
                                .build();

                        return databaseBootstrap.getInvestigationDetectiveDaoRepository()
                                .saveAsync(entity)
                                .thenApply(ignored -> null);
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            CompletableFuture<Void> future = databaseBootstrap.getInvestigationDetectiveDaoRepository()
                    .findByInvestigationUniqueIdentifierAsync(investigationId)
                    .thenAccept(detectives -> {
                        MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                        if (builder != null) {
                            for (InvestigationDetectiveDao dao : detectives) {
                                builder.addDetective(dao.getDetectiveUniqueIdentifier(), dao.getProgress());
                            }
                        }
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull String getModuleName() {
        return "Detectives";
    }
}

