package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.item.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ItemClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ItemClueDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads all item clue rows from the {@code item_clues} table.
 */
public final class ItemCluesModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(
            @NotNull MurderInvestigationDto dto,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (ClueDto clue : dto.clues()) {
            if (clue instanceof ItemClueDto itemClue) {
                // First check if clue already exists to avoid duplicate key error
                CompletableFuture<Void> future = databaseBootstrap.getItemClueDaoRepository()
                        .findByColumnAsync("clue_unique_identifier", itemClue.getUniqueIdentifier())
                        .thenCompose(existing -> {
                            if (!existing.isEmpty()) {
                                // Clue already saved, skip insert
                                return CompletableFuture.completedFuture(null);
                            }
                            ItemClueDaoImpl entity = toEntity(dto.uniqueIdentifier(), itemClue);
                            return databaseBootstrap.getItemClueDaoRepository()
                                    .saveAsync(entity)
                                    .thenApply(ignored -> null);
                        });
                futures.add(future);
            }
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    /**
     * Loads all item clues for the given investigations
     *
     * @param builders map of investigation UUID to builder accumulating loaded data
     * @param databaseBootstrap  provides access to generated DAO repositories
     * @return a CompletableFuture that completes when all item clues have been loaded and added to their respective builders
     */
    @Override
    public @NotNull CompletableFuture<Void> loadAsync(
            @NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            CompletableFuture<Void> future = databaseBootstrap.getItemClueDaoRepository()
                    .findByColumnAsync("investigation_uuid", investigationId)
                    .thenAccept(itemClues -> {
                        MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                        if (builder != null) {
                            for (ItemClueDao dao : itemClues) {
                                ItemClueDto clueDto = fromEntity(dao);
                                builder.addClue(clueDto);
                            }
                        }
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private ItemClueDaoImpl toEntity(@NotNull UUID investigationUuid, @NotNull ItemClueDto dto) {
        KeyedDescribableDto kd = dto.keyedDescribable();
        LocationDto loc = dto.location();

        return ItemClueDaoImpl.builder()
                .uniqueIdentifier(dto.getUniqueIdentifier())
                .investigationUniqueIdentifier(investigationUuid)
                .ownerUniqueIdentifier(dto.clueOwnerUniqueIdentifier())
                .clueType(ClueType.ITEM.name())
                .key(kd.keyValue())
                .namespace(kd.keyNamespace())
                .name(kd.describable().namePlainText())
                .description(kd.describable().descriptionPlainText())
                .worldUniqueIdentifier(loc.world())
                .x(loc.x())
                .y(loc.y())
                .z(loc.z())
                .yaw(0.0f)
                .pitch(0.0f)
                .itemBytes(dto.itemBytes())
                .build();
    }

    private @NotNull ItemClueDto fromEntity(@NotNull ItemClueDao dao) {
        KeyedDescribableDto keyedDescribable = new KeyedDescribableDtoImp(
                dao.getNamespace(),
                dao.getKey(),
                new DescribableDtoImp(dao.getName(), dao.getDescription())
        );

        LocationDto location = LocationDto.of(
                dao.getWorldUniqueIdentifier(),
                dao.getX(),
                dao.getY(),
                dao.getZ()
        );

        return new ItemClueDtoImp(
                dao.getUniqueIdentifier(),
                dao.getOwnerUniqueIdentifier(),
                keyedDescribable,
                location,
                dao.getItemBytes(),
                dao.getInvestigationUniqueIdentifier()
        );
    }

    @Override
    public @NotNull String getModuleName() {
        return "ItemClues";
    }
}
