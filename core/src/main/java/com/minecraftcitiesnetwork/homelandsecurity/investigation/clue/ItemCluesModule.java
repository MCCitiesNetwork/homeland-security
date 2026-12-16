package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads all item clue rows from the {@code ItemClue} table.
 */
public final class ItemCluesModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;

    public ItemCluesModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** The item clues not yet stored. A clue never changes once found, so one stored is left alone. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        for (ClueDto clue : dto.clues()) {
            if (clue instanceof ItemClueDto itemClue && !stored.hasItemClue(itemClue.uniqueIdentifier())) {
                session.getMapper(ItemClueMapper.class).insertIfAbsent(toEntity(dto.uniqueIdentifier(), itemClue));
                stored.itemClueWritten(itemClue.uniqueIdentifier());
            }
        }
    }

    /** One query for the item clues of every case in scope, handed to each case's builder. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(ItemClueMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(this::loaded);
    }

    private @NotNull Loaded loaded(@NotNull List<ItemClueEntity> rows) {
        return builders -> {
            for (ItemClueEntity row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUuid());
                if (builder != null) {
                    builder.addClue(fromEntity(row));
                }
            }
        };
    }

    private @NotNull ItemClueEntity toEntity(@NotNull UUID investigationUuid, @NotNull ItemClueDto dto) {
        return ItemClueEntity.of(ClueColumns.of(investigationUuid, dto, ClueType.ITEM.name()),
                dto.clueOwnerUniqueIdentifier(), dto.itemBytes());
    }

    private @NotNull ItemClueDto fromEntity(@NotNull ItemClueEntity row) {
        ClueColumns clue = row.clue();
        return new ItemClueDtoImp(
                clue.clueUniqueIdentifier(),
                row.ownerUuid(),
                clue.keyedDescribable(),
                clue.location(),
                row.itemBytes(),
                clue.investigationUuid()
        );
    }

    @Override
    public @NotNull String moduleName() {
        return "ItemClues";
    }
}
