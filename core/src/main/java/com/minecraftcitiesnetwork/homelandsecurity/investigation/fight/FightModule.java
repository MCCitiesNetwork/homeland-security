package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.FirstPerCase;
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
 * Saves and loads the fight row from the {@code Fight} table.
 */
public final class FightModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;
    private final @NotNull Logger logger;

    public FightModule(@NotNull HomelandDatabase database, @NotNull Logger logger) {
        this.database = database;
        this.logger = logger;
    }

    /** Written once; a fight already stored is left as it is. */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasFight()) {
            return;
        }
        FightDto fight = dto.fight();
        FightEntity row = new FightEntity(
                dto.uniqueIdentifier(),
                fight.fightUniqueIdentifier(),
                fight.fightStart().toEpochMilliUtc(),
                fight.fightEnd().toEpochMilliUtc());

        session.getMapper(FightMapper.class).insertIfAbsent(row);

        // With the fight, because they are part of it and as settled: a case's fight is closed
        // before the case exists, so nobody is told anything in it afterwards.
        StepInNoticeMapper notices = session.getMapper(StepInNoticeMapper.class);
        for (StepInNotice notice : fight.stepInNotices()) {
            notices.insertIfAbsent(StepInNoticeEntity.of(dto.uniqueIdentifier(), notice));
        }
        stored.fightWritten();
    }

    /**
     * One query for the fight of every case in scope, and one for who was told they may step in.
     * A case has one fight; should a case somehow have two, the first in fight order is taken.
     */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        return database
                .query(FightMapper.class, mapper -> mapper.selectIn(scope))
                .thenCombine(database.query(StepInNoticeMapper.class, mapper -> mapper.selectIn(scope)),
                        this::loaded);
    }

    private @NotNull Loaded loaded(@NotNull List<FightEntity> rows, @NotNull List<StepInNoticeEntity> notices) {
        tellUnreadable(notices);
        return builders -> {
            FirstPerCase.of(rows, FightEntity::investigationUuid).forEach((investigation, row) -> {
                MurderInvestigationDtoBuilder builder = builders.get(investigation);
                if (builder != null) {
                    builder.fightUniqueIdentifier(row.fightUniqueIdentifier())
                           .fightStartEpochMs(row.fightStartEpochMs())
                           .fightEndEpochMs(row.fightEndEpochMs());
                }
            });
            for (StepInNoticeEntity notice : notices) {
                MurderInvestigationDtoBuilder builder = builders.get(notice.investigationUuid());
                if (builder != null) {
                    builder.addStepInNotice(notice.notice());
                }
            }
        };
    }

    /** Says once, with how many, that some notices hold only some of their lives, or one below zero. */
    void tellUnreadable(@NotNull List<StepInNoticeEntity> notices) {
        long unreadable = notices.stream().filter(StepInNoticeEntity::hasUnreadableLives).count();
        if (unreadable > 0) {
            StyledLog.warn(logger, "Investigations", unreadable + " stored step-in notices hold only some of their lives, or one below"
                    + " zero, in StepInNotice.attackerLife, victimLife and bystanderLife. Each such notice is read as stored before"
                    + " lives were kept.");
        }
    }

    @Override
    public @NotNull String moduleName() {
        return "Fight";
    }
}
