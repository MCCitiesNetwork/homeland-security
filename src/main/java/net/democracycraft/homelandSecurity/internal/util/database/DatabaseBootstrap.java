package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.PlayerCorpseClueDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.TameableCorpseClueDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.*;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * Creates database tables required for persistence (in FK-safe order).
 */
public final class DatabaseBootstrap {

    private final @NotNull InvestigationDaoRepository investigationDaoRepository;
    private final @NotNull PlayerCorpseClueDaoRepository playerCorpseClueDaoRepository;
    private final @NotNull TameableCorpseClueDaoRepository tameableCorpseClueDaoRepository;
    private final @NotNull MurderInvestigationDaoRepository murderInvestigationDaoRepository;
    private final @NotNull ItemClueDaoRepository itemClueDaoRepository;
    private final @NotNull FightsTableDaoRepository fightsTableDaoRepository;
    private final @NotNull AttacksTableDaoRepository attacksTableDaoRepository;
    private final @NotNull InvestigationScannerLocationsDaoRepository investigationScannerLocationsDaoRepository;
    private final @NotNull InvestigationProgressSessionsTableDaoRepository investigationProgressSessionsDaoRepository;
    private final @NotNull InvestigationSessionCluesTableDaoRepository investigationSessionCluesDaoRepository;
    private final @NotNull InvestigationSessionAwardsTableDaoRepository investigationSessionAwardsDaoRepository;
    private final @NotNull InvestigationDetectiveDaoRepository investigationDetectiveDaoRepository;
    private final @NotNull PoliceRecordDaoRepository policeRecordDaoRepository;
    private final @NotNull CriminalRecordDaoRepository criminalRecordDaoRepository;
    private final @NotNull WantedLevelHistoryDaoRepository wantedLevelHistoryDaoRepository;
    private final @NotNull CaptureHistoryDaoRepository captureHistoryDaoRepository;
    private final @NotNull JailHistoryDaoRepository jailHistoryDaoRepository;
    private final @NotNull JailInventoryDaoRepository jailInventoryDaoRepository;

    private final @NotNull FugitiveStatusDaoRepository fugitiveStatusDaoRepository;
    private final @NotNull FineDebtDaoRepository fineDebtDaoRepository;
    private final @NotNull PlayerSettingsDaoRepository playerSettingsDaoRepository;
    private final @NotNull PlayerKillPairDaoRepository playerKillPairDaoRepository;
    private final @NotNull PlayerKillTotalDaoRepository playerKillTotalDaoRepository;
    private final @NotNull ReplaySessionDaoRepository replaySessionDaoRepository;
    private final @NotNull MySQLManager mysql;
    private final @NotNull HomelandSecurity plugin;

    public DatabaseBootstrap(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.mysql = this.plugin.getMySQLManager();
        this.investigationScannerLocationsDaoRepository = new InvestigationScannerLocationsDaoRepository(mysql);
        this.investigationProgressSessionsDaoRepository = new InvestigationProgressSessionsTableDaoRepository(mysql);
        this.investigationSessionCluesDaoRepository = new InvestigationSessionCluesTableDaoRepository(mysql);
        this.investigationSessionAwardsDaoRepository = new InvestigationSessionAwardsTableDaoRepository(mysql);
        this.investigationDaoRepository = new InvestigationDaoRepository(mysql);
        this.attacksTableDaoRepository = new AttacksTableDaoRepository(mysql);
        this.fightsTableDaoRepository = new FightsTableDaoRepository(mysql);
        this.itemClueDaoRepository = new ItemClueDaoRepository(mysql);
        this.murderInvestigationDaoRepository = new MurderInvestigationDaoRepository(mysql);
        this.tameableCorpseClueDaoRepository = new TameableCorpseClueDaoRepository(mysql);
        this.playerCorpseClueDaoRepository = new PlayerCorpseClueDaoRepository(mysql);
        this.investigationDetectiveDaoRepository = new InvestigationDetectiveDaoRepository(mysql);
        this.policeRecordDaoRepository = new PoliceRecordDaoRepository(mysql);
        this.criminalRecordDaoRepository = new CriminalRecordDaoRepository(mysql);
        this.wantedLevelHistoryDaoRepository = new WantedLevelHistoryDaoRepository(mysql);
        this.captureHistoryDaoRepository = new CaptureHistoryDaoRepository(mysql);
        this.jailHistoryDaoRepository = new JailHistoryDaoRepository(mysql);
        this.jailInventoryDaoRepository = new JailInventoryDaoRepository(mysql);
        this.fugitiveStatusDaoRepository = new FugitiveStatusDaoRepository(mysql);
        this.fineDebtDaoRepository = new FineDebtDaoRepository(mysql);
        this.playerSettingsDaoRepository = new PlayerSettingsDaoRepository(mysql);
        this.playerKillPairDaoRepository = new PlayerKillPairDaoRepository(mysql);
        this.playerKillTotalDaoRepository = new PlayerKillTotalDaoRepository(mysql);
        this.replaySessionDaoRepository = new ReplaySessionDaoRepository(mysql);
    }

    public @NotNull CompletableFuture<Void> loadTables() {
        // Create tables in order: parent tables first, then children
        // investigations is the parent table - must be created first
        return investigationDaoRepository.createTableIfNotExistsAsync()
                .thenCompose(_ -> {
                    // Create investigation_scanner_locations (standalone, no FK dependencies)
                    return investigationScannerLocationsDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create investigation_progress_sessions (depends on investigations)
                    return investigationProgressSessionsDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create investigation_session_clues (depends on investigation_progress_sessions)
                    return investigationSessionCluesDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create investigation_session_awards (depends on investigation_progress_sessions)
                    return investigationSessionAwardsDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // After investigations is created, create fights (depends on investigations)
                    return fightsTableDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // After fights, create attacks (depends on fights)
                    return attacksTableDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create murder_investigations (depends on investigations)
                    return murderInvestigationDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create player_corpse_clues (depends on investigations)
                    return playerCorpseClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create tameable_corpse_clues (depends on investigations)
                    return tameableCorpseClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create item_clues (depends on investigations)
                    return itemClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create investigation_detectives (depends on investigations)
                    return investigationDetectiveDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create police_records (standalone)
                    return policeRecordDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create criminal_records (standalone)
                    return criminalRecordDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create wanted_level_history (stores wanted level changes with audit trail)
                    return wantedLevelHistoryDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create capture_history (stores arrest records)
                    return captureHistoryDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create jail_history (stores jail events: jailed and released)
                    return jailHistoryDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create jail_inventory (holds belongings taken for the length of a jailing)
                    return jailInventoryDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create fugitive_status (stores fugitive status information)
                    return fugitiveStatusDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create fine_debts (fines levied at jailings, and what is left to pay)
                    return fineDebtDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create player_settings (per-player preferences, one row per player)
                    return playerSettingsDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create player_kill_pairs (kill counts of one killer against one victim)
                    return playerKillPairDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create player_kill_totals (kill counts of one killer across all victims)
                    return playerKillTotalDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(_ -> {
                    // Create replay_sessions (standalone; the restore guarantee for replay viewers)
                    return replaySessionDaoRepository.createTableIfNotExistsAsync();
                })
                .thenRun(() -> StyledLog.debug(plugin.getComponentLogger(), "Database", "All database tables created successfully."))
                .exceptionally(exception -> {
                    logFailedTableCreation("database tables", exception);
                    throw new RuntimeException("Failed to create database tables", exception);
                });
    }

    private void logFailedTableCreation(@NotNull String tableName, @NotNull Throwable exception) {
        StyledLog.error(plugin.getComponentLogger(), "Database", "Failed to create " + tableName + " table", exception);
    }

    public @NotNull AttacksTableDaoRepository getAttacksTableDaoRepository() {
        return attacksTableDaoRepository;
    }

    public @NotNull FightsTableDaoRepository getFightsTableDaoRepository() {
        return fightsTableDaoRepository;
    }

    public @NotNull ItemClueDaoRepository getItemClueDaoRepository() {
        return itemClueDaoRepository;
    }

    public @NotNull MurderInvestigationDaoRepository getMurderInvestigationDaoRepository() {
        return murderInvestigationDaoRepository;
    }

    public @NotNull PlayerCorpseClueDaoRepository getPlayerCorpseClueDaoRepository() {
        return playerCorpseClueDaoRepository;
    }

    public @NotNull TameableCorpseClueDaoRepository getTameableCorpseClueDaoRepository() {
        return tameableCorpseClueDaoRepository;
    }

    public @NotNull InvestigationDaoRepository getInvestigationDaoRepository() {
        return investigationDaoRepository;
    }

    public @NotNull MySQLManager getMySQLManager() {
        return mysql;
    }

    public @NotNull InvestigationScannerLocationsDaoRepository getInvestigationScannerLocationsDaoRepository() {
        return investigationScannerLocationsDaoRepository;
    }

    public @NotNull InvestigationProgressSessionsTableDaoRepository getInvestigationProgressSessionsDaoRepository() {
        return investigationProgressSessionsDaoRepository;
    }

    public @NotNull InvestigationSessionCluesTableDaoRepository getInvestigationSessionCluesDaoRepository() {
        return investigationSessionCluesDaoRepository;
    }

    public @NotNull InvestigationSessionAwardsTableDaoRepository getInvestigationSessionAwardsDaoRepository() {
        return investigationSessionAwardsDaoRepository;
    }

    public @NotNull InvestigationDetectiveDaoRepository getInvestigationDetectiveDaoRepository() {
        return investigationDetectiveDaoRepository;
    }

    public @NotNull PoliceRecordDaoRepository getPoliceRecordDaoRepository() {
        return policeRecordDaoRepository;
    }

    public @NotNull CriminalRecordDaoRepository getCriminalRecordDaoRepository() {
        return criminalRecordDaoRepository;
    }

    public @NotNull WantedLevelHistoryDaoRepository getWantedLevelHistoryDaoRepository() {
        return wantedLevelHistoryDaoRepository;
    }

    public @NotNull CaptureHistoryDaoRepository getCaptureHistoryDaoRepository() {
        return captureHistoryDaoRepository;
    }

    public @NotNull JailHistoryDaoRepository getJailHistoryDaoRepository() {
        return jailHistoryDaoRepository;
    }

    public @NotNull JailInventoryDaoRepository getJailInventoryDaoRepository() {
        return jailInventoryDaoRepository;
    }

    public @NotNull FugitiveStatusDaoRepository getFugitiveStatusDaoRepository() {
        return fugitiveStatusDaoRepository;
    }

    public @NotNull FineDebtDaoRepository getFineDebtDaoRepository() {
        return fineDebtDaoRepository;
    }

    public @NotNull PlayerSettingsDaoRepository getPlayerSettingsDaoRepository() {
        return playerSettingsDaoRepository;
    }

    public @NotNull PlayerKillPairDaoRepository getPlayerKillPairDaoRepository() {
        return playerKillPairDaoRepository;
    }

    public @NotNull PlayerKillTotalDaoRepository getPlayerKillTotalDaoRepository() {
        return playerKillTotalDaoRepository;
    }

    public @NotNull ReplaySessionDaoRepository getReplaySessionDaoRepository() {
        return replaySessionDaoRepository;
    }
}
