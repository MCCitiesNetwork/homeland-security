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
import java.util.stream.Collectors;

/**
 * Saves and loads detective assignments from the {@code investigation_detectives} table.
 */
public final class DetectivesModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        Collection<DetectiveDto> detectives = dto.detectives();

        // The stored rows are reconciled against the investigation rather than only appended to:
        // a detective who was dropped, whether by an admin or by the inactivity rules, must not be
        // restored the next time the investigation is loaded.
        return databaseBootstrap.getInvestigationDetectiveDaoRepository()
                .findByInvestigationUniqueIdentifierAsync(dto.uniqueIdentifier())
                .thenCompose(existingList -> {
                    Set<UUID> assignedDetectives = detectives.stream()
                            .map(DetectiveDto::detectiveUniqueIdentifier)
                            .collect(Collectors.toSet());

                    Set<UUID> storedDetectives = existingList.stream()
                            .map(InvestigationDetectiveDao::getDetectiveUniqueIdentifier)
                            .collect(Collectors.toSet());

                    List<CompletableFuture<?>> operations = new ArrayList<>();

                    for (InvestigationDetectiveDao stored : existingList) {
                        if (!assignedDetectives.contains(stored.getDetectiveUniqueIdentifier())) {
                            operations.add(databaseBootstrap.getInvestigationDetectiveDaoRepository()
                                    .deleteAsync(stored));
                        }
                    }

                    for (DetectiveDto detective : detectives) {
                        if (storedDetectives.contains(detective.detectiveUniqueIdentifier())) {
                            // Already stored; inserting again would violate the primary key.
                            continue;
                        }

                        InvestigationDetectiveDaoImpl entity = InvestigationDetectiveDaoImpl.builder()
                                .assignmentUniqueIdentifier(UUID.randomUUID())
                                .investigationUniqueIdentifier(dto.uniqueIdentifier())
                                .detectiveUniqueIdentifier(detective.detectiveUniqueIdentifier())
                                .progress(detective.progress())
                                .build();

                        operations.add(databaseBootstrap.getInvestigationDetectiveDaoRepository()
                                .saveAsync(entity));
                    }

                    return CompletableFuture.allOf(operations.toArray(new CompletableFuture<?>[0]));
                });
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

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]));
    }

    @Override
    public @NotNull String getModuleName() {
        return "Detectives";
    }
}

