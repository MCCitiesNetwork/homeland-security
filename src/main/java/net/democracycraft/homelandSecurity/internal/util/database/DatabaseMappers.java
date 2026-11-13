package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaptureHistoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CorpseClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CriminalRecordMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.DetectiveMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FightMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FineDebtMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FugitiveStatusMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationProgressSessionMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionAwardMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ItemClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailInventoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.MurderInvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillPairMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillTotalMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerSettingsMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PoliceRecordMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ReplaySessionMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.WantedLevelHistoryMapper;

import java.util.List;

/**
 * Every MyBatis mapper {@link HomelandDatabase} registers, written out by hand: MyBatis finds a
 * package's classes by listing it, which a plugin jar does not reliably allow. A mapper missing
 * from here would fail at its first call, not at boot, so {@code DatabaseMappersTest} holds this
 * list to the interfaces in the mapper package.
 */
public final class DatabaseMappers {

    public static final List<Class<?>> ALL = List.of(
            AttackMapper.class,
            CaptureHistoryMapper.class,
            CorpseClueMapper.class,
            CriminalRecordMapper.class,
            DetectiveMapper.class,
            FightMapper.class,
            FineDebtMapper.class,
            FugitiveStatusMapper.class,
            InvestigationMapper.class,
            InvestigationProgressSessionMapper.class,
            InvestigationScannerLocationMapper.class,
            InvestigationSessionAwardMapper.class,
            InvestigationSessionClueMapper.class,
            ItemClueMapper.class,
            JailHistoryMapper.class,
            JailInventoryMapper.class,
            MurderInvestigationMapper.class,
            PlayerKillPairMapper.class,
            PlayerKillTotalMapper.class,
            PlayerSettingsMapper.class,
            PoliceRecordMapper.class,
            RecordVoidMapper.class,
            ReplaySessionMapper.class,
            WantedLevelHistoryMapper.class
    );

    private DatabaseMappers() {
    }
}
