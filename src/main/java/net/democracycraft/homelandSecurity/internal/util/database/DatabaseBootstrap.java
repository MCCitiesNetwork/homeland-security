package net.democracycraft.homelandSecurity.internal.util.database;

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

    private final InvestigationDaoRepository investigationDaoRepository;
    private final PlayerCorpseClueDaoRepository playerCorpseClueDaoRepository;
    private final TameableCorpseClueDaoRepository tameableCorpseClueDaoRepository;
    private final MurderInvestigationDaoRepository murderInvestigationDaoRepository;
    private final ItemClueDaoRepository itemClueDaoRepository;
    private final FightsTableDaoRepository fightsTableDaoRepository;
    private final AttacksTableDaoRepository attacksTableDaoRepository;
    private final InvestigationScannerLocationsDaoRepository investigationScannerLocationsDaoRepository;
    private final InvestigationDetectiveDaoRepository investigationDetectiveDaoRepository;
    private final PoliceRecordDaoRepository policeRecordDaoRepository;
    private final CriminalRecordDaoRepository criminalRecordDaoRepository;
    private final WantedLevelHistoryDaoRepository wantedLevelHistoryDaoRepository;
    private final MySQLManager mysql;
    private final HomelandSecurity plugin;

    public DatabaseBootstrap(HomelandSecurity plugin) {
        this.plugin = plugin;
        this.mysql = this.plugin.getMySQLManager();
        this.investigationScannerLocationsDaoRepository = new InvestigationScannerLocationsDaoRepository(mysql);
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
    }

    public CompletableFuture<Void> loadTables() {
        // Create tables in FK-safe order: parent tables first, then children
        // investigations is the parent table - must be created first
        return investigationDaoRepository.createTableIfNotExistsAsync()
                .thenCompose(ignored -> {
                    // Create investigation_scanner_locations (standalone, no FK dependencies)
                    return investigationScannerLocationsDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // After investigations is created, create fights (depends on investigations)
                    return fightsTableDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // After fights, create attacks (depends on fights)
                    return attacksTableDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create murder_investigations (depends on investigations)
                    return murderInvestigationDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create player_corpse_clues (depends on investigations)
                    return playerCorpseClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create tameable_corpse_clues (depends on investigations)
                    return tameableCorpseClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create item_clues (depends on investigations)
                    return itemClueDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create investigation_detectives (depends on investigations)
                    return investigationDetectiveDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create police_records (standalone)
                    return policeRecordDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create criminal_records (standalone)
                    return criminalRecordDaoRepository.createTableIfNotExistsAsync();
                })
                .thenCompose(ignored -> {
                    // Create wanted_level_history (standalone)
                    return wantedLevelHistoryDaoRepository.createTableIfNotExistsAsync();
                })
                .thenRun(() -> plugin.getLogger().info("All database tables created successfully."))
                .exceptionally(exception -> {
                    logFailedTableCreation("database tables", exception);
                    throw new RuntimeException("Failed to create database tables", exception);
                });
    }

    private void logFailedTableCreation(@NotNull String tableName, @NotNull Throwable exception) {
        plugin.getLogger().severe("Failed to create " + tableName + " table");
        exception.printStackTrace();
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
}
