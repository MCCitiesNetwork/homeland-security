package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.FirstPerCase;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FightMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FightRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the fight row from the {@code fights} table.
 */
public final class FightModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

    public FightModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** Written once; a fight already stored is left as it is. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasFight()) {
            return;
        }
        FightDto fight = dto.fight();
        FightRow row = new FightRow(
                dto.uniqueIdentifier(),
                fight.getFightUniqueIdentifier(),
                fight.getFightStart().toEpochMilliUtc(),
                fight.getFightEnd().toEpochMilliUtc());

        session.getMapper(FightMapper.class).insertIfAbsent(row);
        stored.fightWritten();
    }

    /**
     * One query for the fight of every case in scope. A case has one; should a case somehow have
     * two, the first in fight order is taken.
     */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(FightMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(FightModule::loaded);
    }

    private static @NotNull Loaded loaded(@NotNull List<FightRow> rows) {
        return builders ->
                FirstPerCase.of(rows, FightRow::investigationUuid).forEach((investigation, row) -> {
                    MurderInvestigationDtoBuilder builder = builders.get(investigation);
                    if (builder != null) {
                        builder.fightUniqueIdentifier(row.fightUniqueIdentifier())
                               .fightStartEpochMs(row.fightStartEpochMs())
                               .fightEndEpochMs(row.fightEndEpochMs());
                    }
                });
    }

    @Override
    public @NotNull String getModuleName() {
        return "Fight";
    }
}
