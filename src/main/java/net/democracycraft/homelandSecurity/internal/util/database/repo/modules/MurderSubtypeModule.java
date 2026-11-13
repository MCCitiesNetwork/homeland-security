package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.MurderInvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.MurderInvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the murder-specific subtype row from the {@code murder-investigations} table.
 */
public final class MurderSubtypeModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

    public MurderSubtypeModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** Written once, when the case is first saved; a row already stored is left as it is. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasSubtype()) {
            return;
        }
        MurderInvestigationRow row = new MurderInvestigationRow(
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

    private static @NotNull Loaded loaded(@NotNull List<MurderInvestigationRow> rows) {
        return builders -> {
            for (MurderInvestigationRow row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUniqueIdentifier());
                if (builder != null) {
                    builder.selfDefence(row.selfDefence())
                           .deathCauseFromString(row.deathCause());
                }
            }
        };
    }

    @Override
    public @NotNull String getModuleName() {
        return "MurderSubtype";
    }
}
