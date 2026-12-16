package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * Saves and loads all attack/damage rows from the {@code Attack} table.
 */
public final class AttacksModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;
    private final @NotNull Logger logger;

    public AttacksModule(@NotNull HomelandDatabase database, @NotNull Logger logger) {
        this.database = database;
        this.logger = logger;
    }

    /** The attacks not yet stored. An attack never changes once recorded, so one stored is left alone. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        // Counted over the whole fight, stored or not, so a hit keeps its place whenever it is written.
        int dealtOrder = 0;
        for (AttackDto attack : dto.fight().attacks()) {
            if (!stored.hasAttack(attack.uniqueIdentifier())) {
                session.getMapper(AttackMapper.class).insertIfAbsent(
                        AttackRowMapper.toEntity(dto.uniqueIdentifier(), attack, dealtOrder));
                stored.attackWritten(attack.uniqueIdentifier());
            }
            dealtOrder++;
        }
    }

    /** One query for the attacks of every case in scope, handed to each case's builder. */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(AttackMapper.class, mapper -> mapper.selectIn(scope))
                .thenApply(this::loaded);
    }

    /**
     * Hands each row to its case. A row whose life cannot be one is read as never kept:
     * it costs only its own row, and is told once a load with how many there were. Its case is then
     * judged as one stored before lives were kept, if the killing blow is such a row.
     */
    private @NotNull Loaded loaded(@NotNull List<AttackEntity> rows) {
        tellUnreadable(rows);
        return builders -> {
            for (AttackEntity row : rows) {
                MurderInvestigationDtoBuilder builder = builders.get(row.investigationUuid());
                if (builder != null) {
                    AttackDto attackDto = AttackRowMapper.fromEntity(row);
                    builder.addAttack(attackDto);
                }
            }
        };
    }

    /** Says once, with how many, that some rows hold only one of their two lives, or one that cannot be one. */
    void tellUnreadable(@NotNull List<AttackEntity> rows) {
        long unreadable = rows.stream().filter(AttackEntity::hasUnreadableLives).count();
        if (unreadable > 0) {
            StyledLog.warn(logger, "Investigations", unreadable + " stored hits hold only one of the two lives, or one below"
                    + " zero, in Attack.attackerLife and Attack.victimSideLife. Each such hit is read as stored before lives were kept.");
        }
    }

    @Override
    public @NotNull String moduleName() {
        return "Attacks";
    }
}
