package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the base investigation row from the {@code investigations} table.
 */
public final class BaseInvestigationModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        // First check if investigation already exists to avoid duplicate key error
        return databaseBootstrap.getInvestigationDaoRepository()
                .findByColumnAsync("investigation_unique_identifier", dto.uniqueIdentifier())
                .thenCompose(existing -> {
                    if (!existing.isEmpty()) {
                        // Investigation already saved, skip insert
                        return CompletableFuture.completedFuture(null);
                    }

                    InvestigationDaoImpl entity = InvestigationDaoImpl.builder()
                            .uniqueIdentifier(dto.uniqueIdentifier())
                            .titlePlainText(dto.titlePlainText())
                            .status(dto.status())
                            .createdAtEpochMs(dto.createdAt().toEpochMilliUtc())
                            .investigationType(InvestigationType.MURDER.name())
                            .build();

                    return databaseBootstrap.getInvestigationDaoRepository()
                            .saveAsync(entity)
                            .thenApply(ignored -> null);
                });
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
                                                       @NotNull DatabaseBootstrap databaseBootstrap) {

        return databaseBootstrap.getInvestigationDaoRepository()
                .findByInvestigationTypeAsync(InvestigationType.MURDER.name())
                .thenAccept(investigations -> {
                    for (InvestigationDao dao : investigations) {
                        UUID id = dao.getUniqueIdentifier();
                        MurderInvestigationDtoBuilder builder = builders.computeIfAbsent(id,
                                k -> new MurderInvestigationDtoBuilder());

                        builder.uniqueIdentifier(id)
                               .titlePlainText(dao.getTitlePlainText())
                               .status(dao.getStatus())
                               .createdAtEpochMs(dao.getCreatedAtEpochMs());
                    }
                });
    }

    @Override
    public @NotNull String getModuleName() {
        return "BaseInvestigation";
    }
}

