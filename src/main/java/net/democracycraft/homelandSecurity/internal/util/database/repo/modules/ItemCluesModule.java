package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.item.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ClueColumns;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ItemClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ItemClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads all item clue rows from the {@code item_clues} table.
 */
public final class ItemCluesModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

    public ItemCluesModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** The item clues not yet stored. A clue never changes once found, so one stored is left alone. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        for (ClueDto clue : dto.clues()) {
            if (clue instanceof ItemClueDto itemClue && !stored.hasItemClue(itemClue.getUniqueIdentifier())) {
                session.getMapper(ItemClueMapper.class).insertIfAbsent(toEntity(dto.uniqueIdentifier(), itemClue));
                stored.itemClueWritten(itemClue.getUniqueIdentifier());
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

    private @NotNull Loaded loaded(@NotNull List<ItemClueRow> rows) {
        return builders -> {
            for (ItemClueRow row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUuid());
                if (builder != null) {
                    builder.addClue(fromEntity(row));
                }
            }
        };
    }

    private @NotNull ItemClueRow toEntity(@NotNull UUID investigationUuid, @NotNull ItemClueDto dto) {
        return ItemClueRow.of(ClueColumns.of(investigationUuid, dto, ClueType.ITEM.name()),
                dto.clueOwnerUniqueIdentifier(), dto.itemBytes());
    }

    private @NotNull ItemClueDto fromEntity(@NotNull ItemClueRow row) {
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
    public @NotNull String getModuleName() {
        return "ItemClues";
    }
}
