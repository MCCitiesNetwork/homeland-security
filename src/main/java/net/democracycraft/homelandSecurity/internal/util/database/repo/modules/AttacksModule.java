package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads all attack/damage rows from the {@code attacks} table.
 */
public final class AttacksModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

    public AttacksModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /** The attacks not yet stored. An attack never changes once recorded, so one stored is left alone. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        for (AttackDto attack : dto.fight().getAttacks()) {
            if (!stored.hasAttack(attack.getUniqueIdentifier())) {
                session.getMapper(AttackMapper.class).insertIfAbsent(AttackRowMapper.toEntity(dto.uniqueIdentifier(), attack));
                stored.attackWritten(attack.getUniqueIdentifier());
            }
        }
    }

    /** One query for the attacks of every case in scope, handed to each case's builder. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(AttackMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(AttacksModule::loaded);
    }

    private static @NotNull Loaded loaded(@NotNull List<AttackRow> rows) {
        return builders -> {
            for (AttackRow row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUuid());
                if (builder != null) {
                    AttackDto attackDto = AttackRowMapper.fromEntity(row);
                    builder.addAttack(attackDto);
                }
            }
        };
    }

    @Override
    public @NotNull String getModuleName() {
        return "Attacks";
    }
}
