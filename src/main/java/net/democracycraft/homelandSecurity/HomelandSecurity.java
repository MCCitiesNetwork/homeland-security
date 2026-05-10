package net.democracycraft.homelandSecurity;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import net.democracycraft.democracyLib.api.DemocracyLibApi;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.service.NexoService;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommand;
import net.democracycraft.homelandSecurity.internal.command.NineOneOneCommand;
import net.democracycraft.homelandSecurity.internal.command.ParentCommand;
import net.democracycraft.homelandSecurity.internal.command.module.RecordCommandModule;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigLoader;
import net.democracycraft.homelandSecurity.internal.data.config.game.*;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.GeneratedMurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.GeneratedInvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.*;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.management.GeneratedClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.region.GeneratedPoliceRegionsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse.CorpseInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.NPCInteractionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.PacketNPCInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene.AsyncCrimeSceneListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.BatonDamageListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.ToolActivationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.BrushablePacketListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.GeneratedClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.GeneratedJailConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.GeneratedJailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailMenuConfigProvider;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.GeneratedCriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.GeneratedPoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedInvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableManagerImp;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.GeneratedInvestigationProgressConfig;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.GeneratedEmergencyTargetingConfig;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.EmergencyTargetingConfig;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.GeneratedMurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame.MinigameClueListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.ClueBrushListener;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.MinigameManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.region.PoliceRegionManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.CrimeSceneManagerImp;
import net.democracycraft.homelandSecurity.internal.service.EmergencyManagerImp;
import net.democracycraft.homelandSecurity.internal.service.MockNexoServiceImp;
import net.democracycraft.homelandSecurity.internal.service.NexoServiceImp;
import net.democracycraft.homelandSecurity.internal.service.RegionServiceImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ToolBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MySqlInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactoryImp;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.InvestigationScannerExtractor;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi {

    private NPCManager npcManager;

    private static HomelandSecurity instance = null;

    private InvestigationManager investigationManager;

    private ClueCollector clueCollector;

    private PacketBrushableManager packetBrushableManager;

    private MojangService<HomelandSecurity> mojangService;

    private PacketEventsAPI<?> packetEventsAPI;

    private MySQLManager mySQLManager;

    private DatabaseBootstrap databaseBootstrap;

    private FightManager fightManager;

    private MurderInvestigationFactory murderInvestigationFactory;

    private DemocracyLibApi democracyApi;

    private DrivenItemClueManager drivenItemClueManager;

    private BrushableAdapterConfig brushableAdapterConfig;

    private MurderCrimeSceneConfig murderCrimeSceneConfig;

    private ToolRegistry toolRegistry;

    private InvestigationMenuConfigProvider investigationMenuConfigProvider;

    private HandCuffsConfig handCuffsConfig;

    private BatonToolConfig batonToolConfig;

    private TaserToolConfig taserToolConfig;

    private MagnifiedGlassConfig magnifiedGlassConfig;

    private InvestigationScannerToolConfig investigationScannerToolConfig;

    private Collection<Location> investigationScannerLocations;

    private GeneratedClueSearchInitMenuConfig clueSearchInitMenuConfig;

    private GeneratedItemClueScannerMenuConfig itemClueScannerMenuConfig;

    private GeneratedInvestigationScannerMainMenuConfig investigationScannerMainMenuConfig;

    private GeneratedPoliceRecordMenuConfig policeRecordMenuConfig;

    private GeneratedCriminalRecordMenuConfig criminalRecordMenuConfig;

    private ToolBootstrap toolBootstrap;

    private PlayerRecordManager playerRecordManager;

    private RegionService regionService;

    private PoliceRegionManager policeRegionManager;

    private InvestigationProgressConfig investigationProgressConfig;

    private InvestigationAccessHelper investigationAccessHelper;

    private MinigameManager minigameManager;

    private GeneratedMurderClueCaptureMinigameConfig murderClueCaptureMinigameConfig;

    private JailingManager jailingManager;

    private CrimeSceneManager crimeSceneManager;

    private JailMenuConfigProvider jailMenuConfigProvider;

    private PoliceRegionsConfig policeRegionsConfig;

    private PepperSprayToolConfig pepperSprayToolConfig;

    private NexoService nexoService;

    private EmergencyManager emergencyManager;

    private EmergencyTargetingConfig emergencyTargetingConfig;

    @Override
    public void onLoad() {
        instance = this;
        this.murderInvestigationFactory = new MurderInvestigationFactoryImp(this);
        this.emergencyManager = new EmergencyManagerImp();
        packetBrushableManager = new PacketBrushableManagerImp();

        packetEventsAPI = SpigotPacketEventsBuilder.build(this);
        PacketEvents.setAPI(packetEventsAPI);
        packetEventsAPI.load();

        registerPacketListeners(
                new BrushablePacketListener(this, packetBrushableManager),
                new AsyncCrimeSceneListener(this),
                new PacketNPCInteractListener(this)
        );

        npcManager = new NPCManagerImp();
        fightManager = new FightManagerImp();
        drivenItemClueManager = new DrivenItemClueManager(this);
        this.crimeSceneManager = new CrimeSceneManagerImp(this);
        this.minigameManager = new MinigameManagerImp();
        this.toolRegistry = new ToolRegistryImp(this);
        this.investigationMenuConfigProvider = new InvestigationMenuConfigProvider(this);
        this.jailMenuConfigProvider = new JailMenuConfigProvider();

        saveDefaultConfig();
    }

    public CompletableFuture<Void> reloadHomelandSecurity() {
        this.investigationMenuConfigProvider = new InvestigationMenuConfigProvider(this);

        return reloadHomelandSecurityConfigConfig();
    }

    public void initNexoService(){

        if(this.getServer().getPluginManager().getPlugin("Nexo") != null){
            this.nexoService = new NexoServiceImp();
            getLogger().info("Nexo plugin detected, using NexoServiceImp.");
        } else {
            this.nexoService = new MockNexoServiceImp();
            getLogger().warning("Nexo plugin not detected, using MockNexoServiceImp. Nexo item support will be unavailable.");
        }
    }

    /**
     * Initializes or reloads the tool bootstrap.
     * Must be called AFTER the InvestigationManager is ready.
     */
    public void reloadTools() {
        if (toolBootstrap == null) {
            toolBootstrap = new ToolBootstrap(this);
        }
        toolBootstrap.reloadTools();
    }

    private @NotNull CompletableFuture<Void> reloadHomelandSecurityConfigConfig() {
        return new ConfigLoader(this)
                // Game Configs
                .loadAndTransform(
                        ConfigFolder.CLUE_COLLECTOR, "clue-collector.yml",
                        GeneratedClueCollectorConfig.class,
                        config -> new ClueCollector(this, new ClueCollectorConfig(config)),
                        clueCollector -> this.clueCollector = clueCollector,
                        "ClueCollector"
                )
                .loadAndTransform(
                        ConfigFolder.GAME_CONFIGS, "brushable-adapter-config.yml",
                        GeneratedBrushableAdapterConfig.class,
                        BrushableAdapterConfig::new,
                        config -> this.brushableAdapterConfig = config,
                        "BrushableAdapter"
                )
                .loadAndTransform(
                        ConfigFolder.GAME_CONFIGS, "murder-crime-scene-config.yml",
                        GeneratedMurderCrimeSceneConfig.class,
                        MurderCrimeSceneConfig::new,
                        config -> this.murderCrimeSceneConfig = config,
                        "MurderCrimeScene"
                )
                .loadAndTransform(
                        ConfigFolder.GAME_CONFIGS, "police-regions-config.yml",
                        GeneratedPoliceRegionsConfig.class,
                        PoliceRegionsConfig::new,
                        config -> this.policeRegionsConfig = config,
                        "PoliceRegions"
                )
                .loadAndTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-progress.yml",
                        GeneratedInvestigationProgressConfig.class,
                        InvestigationProgressConfig::new,
                        config -> this.investigationProgressConfig = config,
                        "InvestigationProgress"
                )
                .load(
                        ConfigFolder.GAME_CONFIGS, "murder-clue-capture-minigame.yml",
                        GeneratedMurderClueCaptureMinigameConfig.class,
                        config -> this.murderClueCaptureMinigameConfig = config,
                        "MurderClueCaptureMinigame"
                )

                // Investigation Menu Configs
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-list-menu.yml",
                        GeneratedInvestigationListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationListMenuConfig,
                        "InvestigationListMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "weapon-attack-menu.yml",
                        GeneratedWeaponAttackMenuConfig.class,
                        investigationMenuConfigProvider::setWeaponAttackMenuConfig,
                        "WeaponAttackMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-detail-menu.yml",
                        GeneratedInvestigationDetailMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationDetailMenuConfig,
                        "InvestigationDetailMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-clue-list-menu.yml",
                        GeneratedInvestigationClueListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationClueListMenuConfig,
                        "InvestigationClueListMenu"
                )
                .load(

                        ConfigFolder.INVESTIGATION_MENUS, "investigation-suspect-list-menu.yml",
                        GeneratedInvestigationSuspectListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationSuspectListMenuConfig,
                        "InvestigationSuspectListMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "murder-investigation-detail-menu.yml",
                        GeneratedMurderInvestigationMenuConfig.class,
                        investigationMenuConfigProvider::setMurderInvestigationDetailMenuConfig,
                        "MurderInvestigationDetailMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "fight-detail-menu.yml",
                        GeneratedFightMenuConfig.class,
                        investigationMenuConfigProvider::setFightDetailMenuConfig,
                        "FightDetailMenu"
                )
                .load(
                        ConfigFolder.INVESTIGATION_MENUS, "attack-list-menu.yml",
                        GeneratedAttackListMenuConfig.class,
                        investigationMenuConfigProvider::setAttackListMenuConfig,
                        "AttackListMenu"
                )

                // Tool Configs
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "handcuffs-config.yml",
                        GeneratedHandCuffsConfig.class,
                        HandCuffsConfig::new,
                        config -> this.handCuffsConfig = config,
                        "HandCuffs"
                )
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "baton-config.yml",
                        GeneratedBatonToolConfig.class,
                        BatonToolConfig::new,
                        config -> this.batonToolConfig = config,
                        "Baton"
                )
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "taser-config.yml",
                        GeneratedPepperSprayToolConfig.class,
                        TaserToolConfig::new,
                        config -> this.taserToolConfig = config,
                        "Taser"
                )
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "magnified-glass-config.yml",
                        GeneratedMagnifiedGlassConfig.class,
                        MagnifiedGlassConfig::new,
                        config -> this.magnifiedGlassConfig = config,
                        "MagnifiedGlass"
                )
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "investigation-scanner-config.yml",
                        GeneratedInvestigationScannerToolConfig.class,
                        InvestigationScannerToolConfig::new,
                        config -> this.investigationScannerToolConfig = config,
                        "InvestigationScanner"
                )
                .loadAndTransform(
                        ConfigFolder.TOOL_CONFIGS, "pepperspray-config.yml",
                        GeneratedPepperSprayToolConfig.class,
                        PepperSprayToolConfig::new,
                        config -> this.pepperSprayToolConfig = config,
                        "PepperSpray"
                )

                // Menu Configs
                .load(
                        ConfigFolder.MENU_CONFIGS, "clue-search-init-menu.yml",
                        GeneratedClueSearchInitMenuConfig.class,
                        config -> this.clueSearchInitMenuConfig = config,
                        "ClueSearchInitMenu"
                )
                .load(
                        ConfigFolder.MENU_CONFIGS, "item-clue-scanner-menu.yml",
                        GeneratedItemClueScannerMenuConfig.class,
                        config -> this.itemClueScannerMenuConfig = config,
                        "ItemClueScannerMenu"
                )
                .load(
                        ConfigFolder.MENU_CONFIGS, "investigation-scanner-main-menu.yml",
                        GeneratedInvestigationScannerMainMenuConfig.class,
                        config -> this.investigationScannerMainMenuConfig = config,
                        "InvestigationScannerMainMenu"
                )

                // Record Menu Configs
                .load(
                        ConfigFolder.RECORD_MENUS, "police-record-menu.yml",
                        GeneratedPoliceRecordMenuConfig.class,
                        config -> this.policeRecordMenuConfig = config,
                        "PoliceRecordMenu"
                )
                .load(
                        ConfigFolder.RECORD_MENUS, "criminal-record-menu.yml",
                        GeneratedCriminalRecordMenuConfig.class,
                        config -> this.criminalRecordMenuConfig = config,
                        "CriminalRecordMenu"
                )
                // Jail Menus
                .load(
                        ConfigFolder.JAIL_MENUS, "jail-list-menu.yml",
                        GeneratedJailListMenuConfig.class,
                        jailMenuConfigProvider::setJailListMenuConfig,
                        "JailListMenu"
                )
                .load(
                        ConfigFolder.JAIL_MENUS, "jail-confirm-menu.yml",
                        GeneratedJailConfirmMenuConfig.class,
                        jailMenuConfigProvider::setJailConfirmMenuConfig,
                        "JailConfirmMenu"
                )

                // Emergency Configs
                .loadAndTransform(
                        ConfigFolder.GAME_CONFIGS, "emergency-targeting-config.yml",
                        GeneratedEmergencyTargetingConfig.class,
                        EmergencyTargetingConfig::new,
                        config -> this.emergencyTargetingConfig = config,
                        "EmergencyTargeting"
                )

                .loadAll()
                .thenRun(() -> {
                    // After loading all configs, initialize the driven item clue manager
                    drivenItemClueManager.loadClues();
                });
    }


    private void registerCommands(ParentCommand @NonNull ... executors){
        for(ParentCommand parentCommand : executors){
            var command = getCommand(parentCommand.getName());
            if(command != null){
                command.setExecutor(parentCommand);
            }
        }
    }

    @Override
    public void onEnable() {
        democracyApi = DemocracyLibApi.instance(this, true);

        initNexoService();

        registerCommands(
                new HomelandSecurityCommand(this)
        );

        var nineOneOneCommand = getCommand("911");
        if (nineOneOneCommand != null) {
            nineOneOneCommand
                    .setExecutor(new NineOneOneCommand(this));
        }

        FileConfiguration fileConfiguration = getConfig();
        boolean dbEnabled = fileConfiguration.getBoolean("mysql.enabled", true);

        mojangService = democracyApi.getMojangService(this);
        getLogger().info("HomelandSecurity plugin enabled!");

        // Register listeners that don't depend on configs immediately
        ProjectileShotListener projectileShotListener = new ProjectileShotListener(fightManager);

        registerListeners(
                projectileShotListener,
                new DamageRecordListener(fightManager, projectileShotListener),
                new BatonDamageListener(this),
                new BrushableDebugChatListener(this),
                new NPCInteractionListener(this),
                new CorpseInteractListener(this),
                new MinigameClueListener(this),
                new ClueBrushListener(this),
                new ToolActivationListener(this)
        );

        lateInit(dbEnabled);

        saveDefaultConfig();


        packetEventsAPI.init();


    }

    private void lateInit(boolean dbEnabled) {
        new BukkitRunnable() {

            @Override
            public void run() {
                regionService = new RegionServiceImp();

                // Chain: reload configs -> startDatabase (which loads investigations) -> extract scanner locations -> reload tools -> register DeathInvestigationListener
                getLogger().info("[onEnable] Starting initialization chain...");

                // First, load all configs so they're ready when investigations are loaded
                reloadHomelandSecurity()
                        .thenCompose(ignored -> {
                            getLogger().info("[onEnable] Configs loaded, starting database...");
                            policeRegionManager = new PoliceRegionManagerImp(regionService, policeRegionsConfig);
                            jailingManager = new JailingManagerImp(policeRegionManager, regionService);
                            investigationAccessHelper = new InvestigationAccessHelper(investigationProgressConfig);
                            new RecordCommandModule(HomelandSecurity.this);
                            return startDatabase(dbEnabled);
                        })
                        .thenCompose(ignored -> {
                            getLogger().info("[onEnable] Database ready, extracting scanner locations...");
                            return new InvestigationScannerExtractor(instance).extractLocations();
                        })
                        .thenAccept(locations -> {
                            investigationScannerLocations = locations;
                            getLogger().info("[onEnable] InvestigationScanner locations loaded: " + locations.size());
                        })
                        .thenRun(() -> {
                            // Now that InvestigationManager and scanner locations are ready, initialize tools
                            getLogger().info("[onEnable] Initializing tools...");
                            reloadTools();
                            getLogger().info("[onEnable] Tools initialized.");
                        })
                        .thenRun(() -> {
                            // Load police regions after configs are ready
                            if (policeRegionManager != null) {
                                getLogger().info("[onEnable] Loading police regions...");
                                policeRegionManager.loadAllWorlds();
                                getLogger().info("[onEnable] Police regions loaded.");
                            }
                        })
                        .thenRun(() -> getServer().getScheduler().runTask(instance, () -> {
                            getLogger().info("Initialization complete, registering listeners...");
                            registerListeners(new DeathInvestigationListener(instance),
                                    new InvestigationStatusListener(instance),
                                    new ToolActivationListener(instance)
                                    );
                        }))
                        .exceptionally(throwable -> {
                            getLogger().severe("Failed during initialization: " + throwable.getMessage());
                            throwable.printStackTrace();
                            // Still try to register the listener even if something failed
                            getServer().getScheduler().runTask(instance, () -> {
                                getLogger().warning("Attempting to initialize despite errors...");
                                try {
                                    // Initialize empty locations if not set
                                    if (investigationScannerLocations == null) {
                                        investigationScannerLocations = java.util.Collections.emptyList();
                                    }
                                    // Try to initialize tools if InvestigationManager is ready
                                    if (isInvestigationManagerReady()) {
                                        try {
                                            reloadTools();
                                            getLogger().info("Tools initialized (with errors during init).");
                                        } catch (Exception e) {
                                            getLogger().severe("Could not initialize tools: " + e.getMessage());
                                        }
                                    }
                                    registerListeners(new DeathInvestigationListener(instance));
                                    getLogger().info("DeathInvestigationListener registered (with errors during init).");
                                } catch (Exception e) {
                                    getLogger().severe("Could not register DeathInvestigationListener: " + e.getMessage());
                                }
                            });
                            return null;
                        });
            }
        }.runTaskLater(this, 5L);

    }

    private CompletableFuture<Void> startDatabase(boolean dbEnabled) {
        if (!dbEnabled) {
            getLogger().warning("MySQL is disabled via config (mysql.enabled=false). Persistence is disabled.");
            investigationManager = new InvestigationManagerImp();
            playerRecordManager = new PlayerRecordManagerImp(investigationManager, null, null, null);
            return CompletableFuture.completedFuture(null);
        }

        mySQLManager = MySQLManager.fromConfig(this);
        mySQLManager.setupDatabase();
        databaseBootstrap = new DatabaseBootstrap(this);

        InvestigationPersistenceService persistenceService = new MySqlInvestigationPersistenceService(
                mySQLManager,
                databaseBootstrap,
                this
        );

        investigationManager = new InvestigationManagerImp(persistenceService);
        playerRecordManager = new PlayerRecordManagerImp(
                investigationManager,
                databaseBootstrap.getPoliceRecordDaoRepository(),
                databaseBootstrap.getCriminalRecordDaoRepository(),
                databaseBootstrap.getWantedLevelHistoryDaoRepository()
        );
        getLogger().info("InvestigationManager created with persistence support.");

        getLogger().info("[startDatabase] Starting loadTables...");
        return databaseBootstrap.loadTables()
                .thenCompose(ignored -> {
                    getLogger().info("[startDatabase] Database tables are ready, loading investigations...");
                    return persistenceService.loadAllAsync();
                })
                .thenAccept(investigations -> {
                    getLogger().info("[startDatabase] Successfully loaded investigations, startDatabase completing.");
                })
                .exceptionally(throwable -> {
                    getLogger().log(java.util.logging.Level.SEVERE, "[startDatabase] Failed to initialize database", throwable);
                    throw new RuntimeException("Database initialization failed", throwable);
                });
    }

    @Override
    public void onDisable() {
        getLogger().info("HomelandSecurity plugin disabled!");

        // Clean up crime scenes
        if (crimeSceneManager != null) {
            crimeSceneManager.cleanupAll();
        }

        if(democracyApi != null){
            democracyApi.shutdown();
        }

        if (mySQLManager != null) {
            mySQLManager.disconnect();
        }

        packetBrushableManager.restoreAll();
    }


    private void registerPacketListeners(PacketListenerAbstract @NotNull ... listeners){
        for (PacketListenerAbstract listener : listeners) {
            packetEventsAPI.getEventManager().registerListener(listener);
        }
    }

    private void registerListeners(Listener @NonNull ... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }


    @NotNull
    public static HomelandSecurity getInstance() {
        if(instance == null){
            throw new IllegalStateException("HomelandSecurity is not initialized yet.");
        }
        return instance;
    }


    @Override
    public @NotNull NPCManager getNPCManager() {
        if(npcManager == null){
            npcManager = new NPCManagerImp();
        }
        return npcManager;
    }

    @Override
    public @NotNull PepperSprayToolConfig getPepperSprayToolConfig() {
        if(pepperSprayToolConfig == null){
            throw new IllegalStateException("PepperSprayToolConfig is not initialized yet.");
        }
        return pepperSprayToolConfig;
    }

    @Override
    public @NotNull BrushableAdapterConfig getBrushableAdapterConfig() {
        if (brushableAdapterConfig == null) {
            throw new IllegalStateException("BrushableAdapterConfig is not initialized yet.");
        }
        return brushableAdapterConfig;
    }

    @Override
    public @NotNull MurderCrimeSceneConfig getMurderCrimeSceneConfig() {
        if (murderCrimeSceneConfig == null) {
            throw new IllegalStateException("MurderCrimeSceneConfig is not initialized yet.");
        }
        return murderCrimeSceneConfig;
    }

    @Override
    public @NotNull ToolRegistry getToolRegistry() {
        if(toolRegistry == null){
            throw new IllegalStateException("ToolRegistry is not initialized yet.");
        }
        return toolRegistry;
    }

    @NotNull
    @Override
    public MojangService<HomelandSecurity> getMojangService() {
        if(mojangService == null){
            throw new IllegalStateException("MojangService is not initialized yet.");
        }
        return mojangService;
    }

    @Override
    public @NotNull ClueCollector getClueCollector() {
        if (clueCollector == null) {
            throw new IllegalStateException("ClueCollector is not initialized yet.");
        }
        return clueCollector;
    }

    @Override
    public @NotNull MurderInvestigationFactory getMurderInvestigationFactory() {
        if (murderInvestigationFactory == null) {
            throw new IllegalStateException("MurderInvestigationFactory is not initialized yet.");
        }
        return murderInvestigationFactory;
    }

    @Override
    public @NotNull PacketEventsAPI<?> getPacketEventsAPI() {

        return packetEventsAPI;
    }

    public @NotNull JailMenuConfigProvider getJailMenuConfigProvider() {
        if (jailMenuConfigProvider == null) {
            throw new IllegalStateException("JailMenuConfigProvider is not initialized yet.");
        }
        return jailMenuConfigProvider;
    }

    public @NotNull DrivenItemClueManager getDrivenItemClueManager() {
        if (drivenItemClueManager == null) {
            throw new IllegalStateException("DrivenItemClueManager is not initialized yet.");
        }
        return drivenItemClueManager;
    }

    public @NotNull PacketBrushableManager getPacketBrushableManager() {
        if(packetBrushableManager == null){
            throw new IllegalStateException("PacketBrushableManager is not initialized yet.");
        }
        return packetBrushableManager;
    }

    @Override
    public @NotNull InvestigationManager getInvestigationManager() {
        if(investigationManager == null){
            throw new IllegalStateException("InvestigationManager is not initialized yet.");
        }
        return investigationManager;
    }

    /**
     * Checks if the InvestigationManager is ready to be used.
     * @return true if the investigation manager is initialized and ready
     */
    public boolean isInvestigationManagerReady() {
        return investigationManager != null;
    }

    @Override
    public @NotNull MySQLManager getMySQLManager() {
        if (mySQLManager == null) throw new IllegalStateException("MySQLManager is not initialized.");
        return mySQLManager;
    }

    @NotNull
    @Override
    public FightManager getFightManager() {
        if (fightManager == null) throw new IllegalStateException("FightManager is not initialized.");
        return fightManager;
    }

    @Override
    public @NotNull InvestigationMenuConfigProvider getInvestigationMenuConfigProvider() {
        if (investigationMenuConfigProvider == null) {
            throw new IllegalStateException("InvestigationMenuConfigProvider is not initialized yet.");
        }
        return investigationMenuConfigProvider;
    }

    @Override
    public @NotNull HandCuffsConfig getHandCuffsConfig() {
        if (handCuffsConfig == null) {
            throw new IllegalStateException("HandCuffsConfig is not initialized yet.");
        }
        return handCuffsConfig;
    }

    public @NotNull BatonToolConfig getBatonToolConfig() {
        if (batonToolConfig == null) {
            throw new IllegalStateException("BatonToolConfig is not initialized yet.");
        }
        return batonToolConfig;
    }

    public @NotNull TaserToolConfig getTaserToolConfig() {
        if (taserToolConfig == null) {
            throw new IllegalStateException("TaserToolConfig is not initialized yet.");
        }
        return taserToolConfig;
    }

    /**
     * Gets the magnified glass configuration.
     *
     * @return the magnified glass config
     */
    public @NotNull MagnifiedGlassConfig getMagnifiedGlassConfig() {
        if (magnifiedGlassConfig == null) {
            throw new IllegalStateException("MagnifiedGlassConfig is not initialized yet.");
        }
        return magnifiedGlassConfig;
    }

    @Override
    public @NotNull InvestigationScannerToolConfig getInvestigationScannerToolConfig() {
        return investigationScannerToolConfig;
    }

    @Override
    public @NotNull Collection<Location> getInvestigationScannerLocations() {
        if(investigationScannerLocations == null){
            throw new IllegalStateException("InvestigationScanner locations are not loaded yet.");
        }
        return investigationScannerLocations;
    }

    @Override
    public @NotNull GeneratedClueSearchInitMenuConfig getClueSearchInitMenuConfig() {
        if (clueSearchInitMenuConfig == null) {
            throw new IllegalStateException("ClueSearchInitMenuConfig is not initialized yet.");
        }
        return clueSearchInitMenuConfig;
    }

    @Override
    public @NotNull GeneratedItemClueScannerMenuConfig getItemClueScannerMenuConfig() {
        if (itemClueScannerMenuConfig == null) {
            throw new IllegalStateException("ItemClueScannerMenuConfig is not initialized yet.");
        }
        return itemClueScannerMenuConfig;
    }

    @Override
    public @NotNull GeneratedInvestigationScannerMainMenuConfig getInvestigationScannerMainMenuConfig() {
        if (investigationScannerMainMenuConfig == null) {
            throw new IllegalStateException("InvestigationScannerMainMenuConfig is not initialized yet.");
        }
        return investigationScannerMainMenuConfig;
    }

    @Override
    public @NotNull GeneratedPoliceRecordMenuConfig getPoliceRecordMenuConfig() {
        if (policeRecordMenuConfig == null) {
            throw new IllegalStateException("PoliceRecordMenuConfig is not initialized yet.");
        }
        return policeRecordMenuConfig;
    }

    @Override
    public @NotNull GeneratedCriminalRecordMenuConfig getCriminalRecordMenuConfig() {
        if (criminalRecordMenuConfig == null) {
            throw new IllegalStateException("CriminalRecordMenuConfig is not initialized yet.");
        }
        return criminalRecordMenuConfig;
    }

    @Override
    public @NotNull PlayerRecordManager getPlayerRecordManager() {
        if (playerRecordManager == null) {
            throw new IllegalStateException("PlayerRecordManager is not initialized yet.");
        }
        return playerRecordManager;
    }

    @Override
    public @NotNull RegionService getRegionService() {
        if (regionService == null) {
            throw new IllegalStateException("RegionService is not initialized yet.");
        }
        return regionService;
    }

    @Override
    public @NotNull PoliceRegionManager getPoliceRegionManager() {
        if (policeRegionManager == null) {
            throw new IllegalStateException("PoliceRegionManager is not initialized yet.");
        }
        return policeRegionManager;
    }

    /**
     * Gets the investigation progress configuration.
     *
     * @return the investigation progress config
     */
    public @NotNull InvestigationProgressConfig getInvestigationProgressConfig() {
        if (investigationProgressConfig == null) {
            throw new IllegalStateException("InvestigationProgressConfig is not initialized yet.");
        }
        return investigationProgressConfig;
    }

    /**
     * Gets the investigation access helper for checking detective access and progress.
     *
     * @return the investigation access helper
     */
    public @NotNull InvestigationAccessHelper getInvestigationAccessHelper() {
        if (investigationAccessHelper == null) {
            throw new IllegalStateException("InvestigationAccessHelper is not initialized yet.");
        }
        return investigationAccessHelper;
    }

    /**
     * Gets the emergency targeting configuration.
     *
     * @return the emergency targeting config
     */
    public @NotNull EmergencyTargetingConfig getEmergencyTargetingConfig() {
        if (emergencyTargetingConfig == null) {
            throw new IllegalStateException("EmergencyTargetingConfig is not initialized yet.");
        }
        return emergencyTargetingConfig;
    }

    public DatabaseBootstrap getDatabaseBootstrap() {
        return databaseBootstrap;
    }

    /**
     * Gets the minigame manager.
     *
     * @return the minigame manager
     */
    public @NotNull MinigameManager getMinigameManager() {
        if (minigameManager == null) {
            throw new IllegalStateException("MinigameManager is not initialized yet.");
        }
        return minigameManager;
    }

    /**
     * Gets the murder clue capture minigame configuration.
     *
     * @return the minigame config
     */
    public @NotNull GeneratedMurderClueCaptureMinigameConfig getMurderClueCaptureMinigameConfig() {
        if (murderClueCaptureMinigameConfig == null) {
            throw new IllegalStateException("MurderClueCaptureMinigameConfig is not initialized yet.");
        }
        return murderClueCaptureMinigameConfig;
    }

    @Override
    public @NotNull JailingManager getJailingManager() {
        if (jailingManager == null) {
            throw new IllegalStateException("JailingManager is not initialized yet.");
        }
        return jailingManager;
    }

    @Override
    public @NotNull CrimeSceneManager getCrimeSceneManager() {
        if (crimeSceneManager == null) {
            throw new IllegalStateException("CrimeSceneManager is not initialized yet.");
        }
        return crimeSceneManager;
    }

    @Override
    public @NotNull NexoService getNexoService() {
        if(nexoService == null){
            throw new IllegalStateException("NexoService is not initialized yet.");
        }
        return nexoService;
    }

    @Override
    public @NotNull EmergencyManager getEmergencyManager() {
        if (emergencyManager == null) {
            throw new IllegalStateException("EmergencyManager is not initialized yet.");
        }
        return emergencyManager;
    }
}
