package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;

/**
 * Saves and loads the murder-specific subtype row from the {@code MurderInvestigation} table.
 */
public final class MurderSubtypeModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;

    public MurderSubtypeModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** Written once, when the case is first saved; a row already stored is left as it is. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasSubtype()) {
            return;
        }
        MurderInvestigationEntity row = new MurderInvestigationEntity(
                dto.uniqueIdentifier(),
                dto.selfDefence(),
                dto.uniqueIdentifier(), // Corpse clue shares investigation UUID
                dto.deathCause().name());

        session.getMapper(MurderInvestigationMapper.class).insertIfAbsent(row);
        stored.subtypeWritten();
    }

    /** One query for the subtype row of every case in scope, handed to each case's builder. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(MurderInvestigationMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(MurderSubtypeModule::loaded);
    }

    private static @NotNull Loaded loaded(@NotNull List<MurderInvestigationEntity> rows) {
        return builders -> {
            for (MurderInvestigationEntity row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUniqueIdentifier());
                if (builder != null) {
                    builder.selfDefence(row.selfDefence());
                    row.storedDeathCause().ifPresent(builder::deathCause);
                }
            }
        };
    }

    @Override
    public @NotNull String moduleName() {
        return "MurderSubtype";
    }
}
