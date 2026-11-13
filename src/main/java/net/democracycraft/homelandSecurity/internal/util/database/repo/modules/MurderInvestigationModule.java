package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the base investigation row from the {@code investigations} table.
 */
public final class MurderInvestigationModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

    public MurderInvestigationModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /**
     * Inserts the case, or overwrites the stored row with its current title and status. Written only
     * when the title or status differs from what was last stored: the rest of the row never changes.
     */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasInvestigation(dto.titlePlainText(), dto.status())) {
            return;
        }
        InvestigationRow row = new InvestigationRow(
                dto.titlePlainText(),
                dto.status(),
                dto.createdAt().toEpochMilliUtc(),
                InvestigationType.MURDER.name(),
                dto.uniqueIdentifier());

        session.getMapper(InvestigationMapper.class).upsert(row);
        stored.investigationWritten(dto.titlePlainText(), dto.status());
    }

    /** Every case in scope, in one query. Decides which cases the other modules fill in. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(InvestigationMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(MurderInvestigationModule::loaded);
    }

    private static @NotNull Loaded loaded(@NotNull List<InvestigationRow> investigations) {
        return builders -> {
            for (InvestigationRow row : investigations) {
                UUID id = row.investigationUniqueIdentifier();
                MurderInvestigationDtoBuilder builder = builders.computeIfAbsent(id,
                        _ -> new MurderInvestigationDtoBuilder());

                builder.uniqueIdentifier(id)
                       .titlePlainText(row.titlePlainText())
                       .status(row.status())
                       .createdAtEpochMs(row.createdAtEpochMs());
            }
        };
    }

    @Override
    public @NotNull String getModuleName() {
        return "BaseInvestigation";
    }
}
