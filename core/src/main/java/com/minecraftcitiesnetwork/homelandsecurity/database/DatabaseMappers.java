package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.MariaAttackMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.MariaCaptureHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.MariaCorpseClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.MariaCriminalRecordMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MariaDetectiveMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.MariaFightMapper;
import com.minecraftcitiesnetwork.homelandsecurity.fine.MariaFineDebtMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.MariaFugitiveStatusMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MariaInvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.MariaInvestigationProgressSessionMapper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.MariaInvestigationScannerLocationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.MariaInvestigationSessionAwardMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.MariaInvestigationSessionClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.MariaItemClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.MariaJailHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.MariaJailInventoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MariaMurderInvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.MariaPlayerKillPairMapper;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.MariaPlayerKillTotalMapper;
import com.minecraftcitiesnetwork.homelandsecurity.settings.MariaPlayerSettingsMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.MariaPoliceRecordMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.MariaRecordVoidMapper;
import com.minecraftcitiesnetwork.homelandsecurity.replay.MariaReplaySessionMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.MariaStepInNoticeMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.MariaWantedLevelHistoryMapper;

import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * Every MyBatis mapper {@link HomelandDatabase} registers: the MariaDB interface of each, which
 * carries the SQL. Callers ask for the neutral interface it extends ({@code FightMapper}) and
 * {@link HomelandDatabase} hands them this one. The list is written out by hand: MyBatis finds a
 * package's classes by listing it, which a plugin jar does not reliably allow. A mapper missing
 * from here would fail at its first call, not at boot, so {@code DatabaseMappersTest} holds this
 * list to the interfaces in the mapper package.
 */
public final class DatabaseMappers {

    public static final @NotNull List<Class<?>> ALL = List.of(
            MariaAttackMapper.class,
            MariaCaptureHistoryMapper.class,
            MariaCorpseClueMapper.class,
            MariaCriminalRecordMapper.class,
            MariaDetectiveMapper.class,
            MariaFightMapper.class,
            MariaFineDebtMapper.class,
            MariaFugitiveStatusMapper.class,
            MariaInvestigationMapper.class,
            MariaInvestigationProgressSessionMapper.class,
            MariaInvestigationScannerLocationMapper.class,
            MariaInvestigationSessionAwardMapper.class,
            MariaInvestigationSessionClueMapper.class,
            MariaItemClueMapper.class,
            MariaJailHistoryMapper.class,
            MariaJailInventoryMapper.class,
            MariaMurderInvestigationMapper.class,
            MariaPlayerKillPairMapper.class,
            MariaPlayerKillTotalMapper.class,
            MariaPlayerSettingsMapper.class,
            MariaPoliceRecordMapper.class,
            MariaRecordVoidMapper.class,
            MariaReplaySessionMapper.class,
            MariaStepInNoticeMapper.class,
            MariaWantedLevelHistoryMapper.class
    );

    private DatabaseMappers() {
    }
}
