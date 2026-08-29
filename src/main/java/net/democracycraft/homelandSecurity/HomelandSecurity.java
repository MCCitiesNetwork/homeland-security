package net.democracycraft.homelandSecurity;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import net.democracycraft.democracyLib.api.DemocracyLibApi;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.BailService;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailProcessingManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.service.EconomyService;
import net.democracycraft.homelandSecurity.api.service.NexoService;
import net.democracycraft.homelandSecurity.api.service.OfflineMessageService;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommand;
import net.democracycraft.homelandSecurity.internal.command.ShortcutCommand;
import net.democracycraft.homelandSecurity.internal.command.ParentCommand;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigLoader;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.*;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.GeneratedMurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.GeneratedInvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.*;
import net.democracycraft.homelandSecurity.api.service.DetectiveStepManager;
import net.democracycraft.homelandSecurity.api.service.ProcessingGuideManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.GeneratedProcessingGuideConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.ProcessingGuideConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.ProcessingGuideManagerImp;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.GeneratedInvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.GeneratedInvestigationStepsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationStepsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.step.DetectiveStepManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.step.MurderInvestigationStepProvider;
import net.democracycraft.homelandSecurity.api.service.DetectiveNotificationService;
import net.democracycraft.homelandSecurity.api.service.JailNotificationService;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DetectiveNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.management.GeneratedClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.GeneratedDetectiveNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.GeneratedJailNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.GeneratedToolNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.JailNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.ToolNotificationConfig;
import net.democracycraft.homelandSecurity.api.service.ToolNotificationService;
import net.democracycraft.homelandSecurity.internal.service.ToolNotificationServiceImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.FugitiveListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailEscapeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailMineListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailSentenceListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.RestraintEscapeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.HandcuffEscapeListener;
import net.democracycraft.homelandSecurity.internal.service.DetectiveNotificationServiceImp;
import net.democracycraft.homelandSecurity.internal.service.JailNotificationServiceImp;
import net.democracycraft.homelandSecurity.internal.data.config.region.GeneratedPoliceRegionsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse.CorpseInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.DeathInvestigationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.InvestigationSolvedWantedListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.InvestigationStatusListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.DamageRecordListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.ProjectileShotListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.ProcessingRoomListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.NPCInteractionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.PacketNPCInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.CelebrationFireworkListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.progress.DetectiveSectionUnlockListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene.AsyncCrimeSceneListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.BatonDamageListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.InvestigationScannerLocationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.ToolActivationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushableChunkLoadListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushablePacketListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushableProtectionBypassListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.PacketNPCDisplayListener;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.BrushableRestoreJournal;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.GeneratedLockedFeatureNotificationDialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.LockedFeatureNotificationDialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.GeneratedEmergencyDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyReportsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.GeneratedEmergencyReportsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.GeneratedClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedInvestigationScannerAvailableCluesMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedInvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerAvailableCluesMenuConfig;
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
import net.democracycraft.homelandSecurity.internal.gameplay.jail.BailServiceImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailProcessingManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.MinigameManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.region.PoliceRegionManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.region.PoliceRegionFlagRegistry;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region.RegionAsyncStatusListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region.RegionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.CrimeSceneManagerImp;
import net.democracycraft.homelandSecurity.internal.service.EmergencyManagerImp;
import net.democracycraft.homelandSecurity.internal.service.InvestigationLifecycleService;
import net.democracycraft.homelandSecurity.internal.service.InvestigationProgressManagerImp;
import net.democracycraft.homelandSecurity.internal.service.EssentialsOfflineMessageServiceImp;
import net.democracycraft.homelandSecurity.internal.service.MockNexoServiceImp;
import net.democracycraft.homelandSecurity.internal.service.NexoServiceImp;
import net.democracycraft.homelandSecurity.internal.service.UnavailableEconomyServiceImp;
import net.democracycraft.homelandSecurity.internal.service.UnavailableOfflineMessageServiceImp;
import net.democracycraft.homelandSecurity.internal.service.VaultEconomyServiceImp;
import net.democracycraft.homelandSecurity.internal.service.RegionServiceImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ToolBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.data.repository.MySqlInvestigationProgressRepository;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactoryImp;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.InvestigationScannerLocations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi {

    private NPCManager npcManager;

    private static HomelandSecurity instance = null;

    private InvestigationManager investigationManager;

    private ClueCollector clueCollector;

    private PacketBrushableManager packetBrushableManager;

    private BrushableRestoreJournal brushableRestoreJournal;

    private HelpConfig helpConfig;

    private MojangService<HomelandSecurity> mojangService;

    private PacketEventsAPI<?> packetEventsAPI;

    private MySQLManager mySQLManager;

    private DatabaseBootstrap databaseBootstrap;

    private FightManager fightManager;

    private MurderInvestigationFactory murderInvestigationFactory;

    private DemocracyLibApi democracyApi;

    private InvestigationScannerAvailableCluesMenuConfig investigationScannerAvailableCluesMenuConfig;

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

    private GeneratedClueSearchInitMenuConfig clueSearchInitMenuConfig;

    private GeneratedItemClueScannerMenuConfig itemClueScannerMenuConfig;

    private GeneratedInvestigationScannerMainMenuConfig investigationScannerMainMenuConfig;

    private GeneratedPoliceRecordMenuConfig policeRecordMenuConfig;

    private GeneratedCriminalRecordMenuConfig criminalRecordMenuConfig;

    private ToolBootstrap toolBootstrap;

    private PlayerRecordManager playerRecordManager;

    private JailProcessingManager jailProcessingManager;

    private RegionService regionService;

    private PoliceRegionManager policeRegionManager;

    private InvestigationProgressConfig investigationProgressConfig;

    private InvestigationAccessHelper investigationAccessHelper;

    private MinigameManager minigameManager;

    private GeneratedMurderClueCaptureMinigameConfig murderClueCaptureMinigameConfig;

    private JailingManager jailingManager;

    private BailService bailService;

    private BailConfig bailConfig;

    private CrimeSceneManager crimeSceneManager;

    private JailMenuConfigProvider jailMenuConfigProvider;

    private ConfigManager configManager;

    /** Set once the late listener batch registered; the init-failure fallback checks it (see D15). */
    private volatile boolean lateListenersRegistered;

    private PoliceRegionsConfig policeRegionsConfig;

    private PepperSprayToolConfig pepperSprayToolConfig;

    private NexoService nexoService;

    /**
     * Soft-dependency integrations. Unlike every other component these start out on a working
     * fallback instead of null, because they sit at the tail of the notification and payment paths:
     * a getter that threw there would turn a missing optional plugin into a failure inside an
     * unrelated feature. {@link #initIntegrations()} swaps in the real backends when they exist.
     */
    private @NotNull EconomyService economyService = new UnavailableEconomyServiceImp();

    private @NotNull OfflineMessageService offlineMessageService = new UnavailableOfflineMessageServiceImp();

    private EmergencyManager emergencyManager;

    private InvestigationProgressManager investigationProgressManager;

    private EmergencyTargetingConfig emergencyTargetingConfig;

    private LockedFeatureNotificationDialogConfig lockedFeatureNotificationDialogConfig;

    private InvestigationLifecycleConfig investigationLifecycleConfig;

    private InvestigationStepsConfig investigationStepsConfig;

    private DetectiveStepManagerImp detectiveStepManager;

    private ProcessingGuideConfig processingGuideConfig;

    private ProcessingGuideManagerImp processingGuideManager;

    private EmergencyReportsMenuConfig emergencyReportsMenuConfig;

    private EmergencyDetailMenuConfig emergencyDetailMenuConfig;

    private HomelandSecurityCommand homelandSecurityCommand;

    private PoliceRegionFlagRegistry policeRegionFlagRegistry;

    private GeneratedWantedLevelHistoryMenuConfig wantedLevelHistoryMenuConfig;

    private GeneratedWantedEntryMenuConfig wantedEntryMenuConfig;

    private GeneratedWantedListMenuConfig wantedListMenuConfig;

    private GeneratedWantedCreateMenuConfig wantedCreateMenuConfig;

    private GeneratedRecordInvestigationListMenuConfig recordInvestigationListMenuConfig;

    private InvestigationScannerLocations investigationScannerLocationsExtractor;

    private InvestigationLifecycleService investigationLifecycleService;

    private DetectiveNotificationService detectiveNotificationService;

    private DetectiveNotificationConfig detectiveNotificationConfig;

    private JailNotificationService jailNotificationService;

    private JailingConfig jailingConfig;

    private JailNotificationConfig jailNotificationConfig;

    private JailMineConfig jailMineConfig;

    private InvestigationCelebrationConfig investigationCelebrationConfig;

    private ToolNotificationService toolNotificationService;

    private ToolNotificationConfig toolNotificationConfig;

    @Override
    public void onLoad() {
        instance = this;

        new ConfigLoader(this).loadAndTransform( // we just need it for the FlagRegister
                ConfigFolder.GAME_CONFIGS, "police-regions-config.yml",
                GeneratedPoliceRegionsConfig.class,
                PoliceRegionsConfig::new,
                config -> this.policeRegionsConfig = config,
                "PoliceRegions"
        ).loadAll().join();

        this.policeRegionFlagRegistry = new PoliceRegionFlagRegistry(this);
        this.policeRegionFlagRegistry.registerFlags(); // sadly flags cannot be reloaded with config...
        this.murderInvestigationFactory = new MurderInvestigationFactoryImp(this);
        this.emergencyManager = new EmergencyManagerImp(this);
        this.investigationProgressManager = new InvestigationProgressManagerImp();
        this.detectiveNotificationService = new DetectiveNotificationServiceImp(this);
        this.jailNotificationService = new JailNotificationServiceImp(this);
        this.toolNotificationService = new ToolNotificationServiceImp(this);
        this.packetBrushableManager = new PacketBrushableManagerImp();
        this.brushableRestoreJournal = new BrushableRestoreJournal(this);
        this.packetEventsAPI = PacketEvents.getAPI();

        if(!packetEventsAPI.isLoaded()){
            packetEventsAPI.load();
        }

        registerPacketListeners(
                new BrushablePacketListener(this, packetBrushableManager),
                new AsyncCrimeSceneListener(this),
                new PacketNPCInteractListener(this),
                new RegionAsyncStatusListener(this)
        );

        this.npcManager = new NPCManagerImp();
        this.fightManager = new FightManagerImp();
        this.drivenItemClueManager = new DrivenItemClueManager(this);
        this.crimeSceneManager = new CrimeSceneManagerImp(this);
        this.minigameManager = new MinigameManagerImp();
        this.toolRegistry = new ToolRegistryImp(this);
        this.investigationMenuConfigProvider = new InvestigationMenuConfigProvider(this);
        this.jailMenuConfigProvider = new JailMenuConfigProvider();

        saveDefaultConfig();
    }

    public CompletableFuture<Void> reloadHomelandSecurity() {
        return reloadHomelandSecurityConfigConfig()
                .thenRun(() -> getServer().getScheduler().runTask(this, () -> {
                    if (policeRegionManager != null) {
                        policeRegionManager.loadAllWorlds();
                    }
                }));
    }

    /**
     * Picks the backends for the two optional integrations: Vault for taking money and EssentialsX
     * for mailing notifications to players who were not online to read them.
     * <p>
     * What decides is whether the API classes load, not whether a plugin by a given name is present:
     * the implementations are what pull those classes in, so being able to load them is the actual
     * precondition for constructing one, and it also lets a fork that ships the same API work.
     * Which economy Vault hands out is resolved later, on each charge, because economy plugins
     * register with Vault after this runs.
     */
    public void initIntegrations() {
        if (isApiAvailable("net.milkbowl.vault.economy.Economy")) {
            this.economyService = new VaultEconomyServiceImp(this);
            StyledLog.info(getComponentLogger(), "Boot", "Vault detected, bail charges will go through the server economy.");
        } else {
            this.economyService = new UnavailableEconomyServiceImp();
            StyledLog.warn(getComponentLogger(), "Boot", "Vault not detected. Bails cannot be charged and will be refused until Vault and an economy plugin are installed.");
        }

        if (isApiAvailable("net.essentialsx.api.v2.services.mail.MailService")) {
            this.offlineMessageService = new EssentialsOfflineMessageServiceImp(this);
            StyledLog.info(getComponentLogger(), "Boot", "EssentialsX detected, notifications for offline players will be left as mail.");
        } else {
            this.offlineMessageService = new UnavailableOfflineMessageServiceImp();
            StyledLog.warn(getComponentLogger(), "Boot", "EssentialsX not detected. Notifications for offline players will be dropped instead of mailed.");
        }
    }

    /**
     * Reports at boot whether bails can actually be bought, so an unusable bail command is visible
     * in console instead of only surfacing when a player is told bails are unavailable.
     * <p>
     * Runs late on purpose: economy plugins register with Vault while the server is still enabling,
     * so asking during {@link #initIntegrations()} would report a missing economy that is about to
     * appear.
     */
    private void logBailReadiness() {
        boolean operational = bailConfig != null && bailConfig.isOperational();

        if (!operational) {
            StyledLog.warn(getComponentLogger(), "Bail",
                    "Bails are switched off: set enabled to true and rate-per-minute above zero in "
                            + "game-config/bail-config.yml. Until then /hs bail answers that bails are unavailable.");
            return;
        }

        if (!getEconomyService().isAvailable()) {
            StyledLog.warn(getComponentLogger(), "Bail",
                    "Bails are switched on but no economy is connected to charge them, so every payment will be "
                            + "refused. Install Vault together with an economy plugin.");
            return;
        }

        StyledLog.info(getComponentLogger(), "Bail",
                "Bails are ready: " + bailConfig.formatAmount(bailConfig.getRatePerMinute()) + " per minute of sentence.");
    }

    /**
     * Whether a soft-dependency API class can be loaded, without initializing it.
     *
     * @param className the fully qualified class name to probe
     * @return true when the class is on the class path
     */
    private boolean isApiAvailable(@NonNull String className) {
        try {
            Class.forName(className, false, getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    public void initNexoService(){

        if(this.getServer().getPluginManager().getPlugin("Nexo") != null){
            this.nexoService = new NexoServiceImp();
            StyledLog.info(getComponentLogger(), "Boot", "Nexo plugin detected, using NexoServiceImp.");
        } else {
            this.nexoService = new MockNexoServiceImp();
            StyledLog.warn(getComponentLogger(), "Boot", "Nexo plugin not detected, using MockNexoServiceImp. Nexo item support will be unavailable.");
        }
    }

    /**
     * Initializes or reloads the tool bootstrap.
     * Must be called after the InvestigationManager is ready.
     */
    public void reloadTools() {
        if (toolBootstrap == null) {
            toolBootstrap = new ToolBootstrap(this);
        }
        toolBootstrap.reloadTools();
    }

    private @NotNull CompletableFuture<Void> reloadHomelandSecurityConfigConfig() {
        if (configManager == null) {
            configManager = registerConfigs();
        }
        return configManager.reloadAll()
                .thenRun(() -> {
                    // After loading all configs, initialize the driven item clue manager
                    drivenItemClueManager.loadClues();
                    // Surface blank/missing template keys: empty MiniMessage templates silently
                    // disable their surface, so every gap is announced instead of discovered in game.
                    configManager.reportTemplateGaps(this);
                });
    }

    /**
     * Registers every plugin configuration into the {@link ConfigManager}. Runs once: the manager
     * keeps the registry and drives every load and reload from it, and the admin config command
     * reads the same registry for its completions and inspections.
     */
    private @NotNull ConfigManager registerConfigs() {
        return new ConfigManager(this)
                // Game Configs
                .registerTransform(
                        ConfigFolder.CLUE_COLLECTOR, "clue-collector.yml",
                        GeneratedClueCollectorConfig.class,
                        config -> new ClueCollector(this, new ClueCollectorConfig(config)),
                        clueCollector -> this.clueCollector = clueCollector,
                        "ClueCollector"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "brushable-adapter-config.yml",
                        GeneratedBrushableAdapterConfig.class,
                        BrushableAdapterConfig::new,
                        config -> this.brushableAdapterConfig = config,
                        "BrushableAdapter"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "help-config.yml",
                        GeneratedHelpConfig.class,
                        HelpConfig::new,
                        config -> this.helpConfig = config,
                        "Help"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "murder-crime-scene-config.yml",
                        GeneratedMurderCrimeSceneConfig.class,
                        MurderCrimeSceneConfig::new,
                        config -> this.murderCrimeSceneConfig = config,
                        "MurderCrimeScene"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "police-regions-config.yml",
                        GeneratedPoliceRegionsConfig.class,
                        PoliceRegionsConfig::new,
                        config -> this.policeRegionsConfig = config,
                        "PoliceRegions"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-progress.yml",
                        GeneratedInvestigationProgressConfig.class,
                        InvestigationProgressConfig::new,
                        config -> this.investigationProgressConfig = config,
                        "InvestigationProgress"
                )
                .registerTransform(
                        ConfigFolder.NOTIFICATION_CONFIGS, "detective-notifications-config.yml",
                        GeneratedDetectiveNotificationConfig.class,
                        DetectiveNotificationConfig::new,
                        config -> this.detectiveNotificationConfig = config,
                        "DetectiveNotifications"
                )
                .registerTransform(
                        ConfigFolder.NOTIFICATION_CONFIGS, "jail-notifications-config.yml",
                        GeneratedJailNotificationConfig.class,
                        JailNotificationConfig::new,
                        config -> this.jailNotificationConfig = config,
                        "JailNotifications"
                )
                .registerTransform(
                        ConfigFolder.NOTIFICATION_CONFIGS, "tool-notifications-config.yml",
                        GeneratedToolNotificationConfig.class,
                        ToolNotificationConfig::new,
                        config -> this.toolNotificationConfig = config,
                        "ToolNotifications"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "jailing-config.yml",
                        GeneratedJailingConfig.class,
                        JailingConfig::new,
                        config -> this.jailingConfig = config,
                        "Jailing"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "jail-mine-config.yml",
                        GeneratedJailMineConfig.class,
                        generated -> new JailMineConfig(generated, getComponentLogger()),
                        config -> this.jailMineConfig = config,
                        "JailMine"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "bail-config.yml",
                        GeneratedBailConfig.class,
                        generated -> new BailConfig(generated, getComponentLogger()),
                        config -> this.bailConfig = config,
                        "Bail"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "processing-guide-config.yml",
                        GeneratedProcessingGuideConfig.class,
                        ProcessingGuideConfig::new,
                        config -> this.processingGuideConfig = config,
                        "ProcessingGuide"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-steps-config.yml",
                        GeneratedInvestigationStepsConfig.class,
                        InvestigationStepsConfig::new,
                        config -> this.investigationStepsConfig = config,
                        "InvestigationSteps"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-celebration-config.yml",
                        GeneratedInvestigationCelebrationConfig.class,
                        generated -> new InvestigationCelebrationConfig(generated, getComponentLogger()),
                        config -> this.investigationCelebrationConfig = config,
                        "InvestigationCelebration"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "murder-clue-capture-minigame.yml",
                        GeneratedMurderClueCaptureMinigameConfig.class,
                        config -> this.murderClueCaptureMinigameConfig = config,
                        "MurderClueCaptureMinigame"
                )

                // Investigation Menu Configs
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-list-menu.yml",
                        GeneratedInvestigationListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationListMenuConfig,
                        "InvestigationListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "weapon-attack-menu.yml",
                        GeneratedWeaponAttackMenuConfig.class,
                        investigationMenuConfigProvider::setWeaponAttackMenuConfig,
                        "WeaponAttackMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-detail-menu.yml",
                        GeneratedInvestigationDetailMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationDetailMenuConfig,
                        "InvestigationDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-clue-list-menu.yml",
                        GeneratedInvestigationClueListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationClueListMenuConfig,
                        "InvestigationClueListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-item-clue-menu.yml",
                        GeneratedInvestigationItemClueMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationItemClueMenuConfig,
                        "InvestigationItemClueMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-corpse-clue-menu.yml",
                        GeneratedInvestigationCorpseClueMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationCorpseClueMenuConfig,
                        "InvestigationCorpseClueMenu"
                )
                .register(

                        ConfigFolder.INVESTIGATION_MENUS, "investigation-suspect-list-menu.yml",
                        GeneratedInvestigationSuspectListMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationSuspectListMenuConfig,
                        "InvestigationSuspectListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "suspect-detail-menu.yml",
                        GeneratedSuspectDetailMenuConfig.class,
                        investigationMenuConfigProvider::setSuspectDetailMenuConfig,
                        "SuspectDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-steps-menu.yml",
                        GeneratedInvestigationStepsMenuConfig.class,
                        investigationMenuConfigProvider::setInvestigationStepsMenuConfig,
                        "InvestigationStepsMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "step-detail-menu.yml",
                        GeneratedStepDetailMenuConfig.class,
                        investigationMenuConfigProvider::setStepDetailMenuConfig,
                        "StepDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "victim-detail-menu.yml",
                        GeneratedVictimDetailMenuConfig.class,
                        investigationMenuConfigProvider::setVictimDetailMenuConfig,
                        "VictimDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "murder-investigation-detail-menu.yml",
                        GeneratedMurderInvestigationMenuConfig.class,
                        investigationMenuConfigProvider::setMurderInvestigationDetailMenuConfig,
                        "MurderInvestigationDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "fight-detail-menu.yml",
                        GeneratedFightMenuConfig.class,
                        investigationMenuConfigProvider::setFightDetailMenuConfig,
                        "FightDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "attack-list-menu.yml",
                        GeneratedAttackListMenuConfig.class,
                        investigationMenuConfigProvider::setAttackListMenuConfig,
                        "AttackListMenu"
                )

                // Tool Configs
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "handcuffs-config.yml",
                        GeneratedHandCuffsConfig.class,
                        HandCuffsConfig::new,
                        config -> this.handCuffsConfig = config,
                        "HandCuffs"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "baton-config.yml",
                        GeneratedBatonToolConfig.class,
                        BatonToolConfig::new,
                        config -> this.batonToolConfig = config,
                        "Baton"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "taser-config.yml",
                        GeneratedTaserToolConfig.class,
                        TaserToolConfig::new,
                        config -> this.taserToolConfig = config,
                        "Taser"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "magnified-glass-config.yml",
                        GeneratedMagnifiedGlassConfig.class,
                        MagnifiedGlassConfig::new,
                        config -> this.magnifiedGlassConfig = config,
                        "MagnifiedGlass"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "investigation-scanner-config.yml",
                        GeneratedInvestigationScannerToolConfig.class,
                        InvestigationScannerToolConfig::new,
                        config -> this.investigationScannerToolConfig = config,
                        "InvestigationScanner"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "pepperspray-config.yml",
                        GeneratedPepperSprayToolConfig.class,
                        PepperSprayToolConfig::new,
                        config -> this.pepperSprayToolConfig = config,
                        "PepperSpray"
                )

                // Menu Configs
                .register(
                        ConfigFolder.MENU_CONFIGS, "clue-search-init-menu.yml",
                        GeneratedClueSearchInitMenuConfig.class,
                        config -> this.clueSearchInitMenuConfig = config,
                        "ClueSearchInitMenu"
                )
                .register(
                        ConfigFolder.MENU_CONFIGS, "item-clue-scanner-menu.yml",
                        GeneratedItemClueScannerMenuConfig.class,
                        config -> this.itemClueScannerMenuConfig = config,
                        "ItemClueScannerMenu"
                )
                .registerTransform(
                        ConfigFolder.MENU_CONFIGS, "investigation-scanner-available-clues-menu.yml",
                        GeneratedInvestigationScannerAvailableCluesMenuConfig.class,
                        InvestigationScannerAvailableCluesMenuConfig::new,
                        config -> this.investigationScannerAvailableCluesMenuConfig = config,
                        "InvestigationScannerAvailableCluesMenu"
                )
                .register(
                        ConfigFolder.MENU_CONFIGS, "investigation-scanner-main-menu.yml",
                        GeneratedInvestigationScannerMainMenuConfig.class,
                        config -> this.investigationScannerMainMenuConfig = config,
                        "InvestigationScannerMainMenu"
                )

                // Record Menu Configs
                .register(
                        ConfigFolder.RECORD_MENUS, "police-record-menu.yml",
                        GeneratedPoliceRecordMenuConfig.class,
                        config -> this.policeRecordMenuConfig = config,
                        "PoliceRecordMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "criminal-record-menu.yml",
                        GeneratedCriminalRecordMenuConfig.class,
                        config -> this.criminalRecordMenuConfig = config,
                        "CriminalRecordMenu"
                )
                .register(ConfigFolder.RECORD_MENUS, "record-investigation-menu.yml",
                        GeneratedRecordInvestigationListMenuConfig.class,
                        config -> this.recordInvestigationListMenuConfig = config,
                        "RecordInvestigationMenu")
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-level-history-menu.yml",
                        GeneratedWantedLevelHistoryMenuConfig.class,
                        config -> wantedLevelHistoryMenuConfig = config,
                        "WantedLevelHistoryMenuConfig"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-entry-menu.yml",
                        GeneratedWantedEntryMenuConfig.class,
                        config -> wantedEntryMenuConfig = config,
                        "WantedEntryMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-list-menu.yml",
                        GeneratedWantedListMenuConfig.class,
                        config -> wantedListMenuConfig = config,
                        "WantedListMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-create-menu.yml",
                        GeneratedWantedCreateMenuConfig.class,
                        config -> wantedCreateMenuConfig = config,
                        "WantedCreateMenu"
                )

                // Jail Menus
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-list-menu.yml",
                        GeneratedJailListMenuConfig.class,
                        jailMenuConfigProvider::setJailListMenuConfig,
                        "JailListMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-confirm-menu.yml",
                        GeneratedJailConfirmMenuConfig.class,
                        jailMenuConfigProvider::setJailConfirmMenuConfig,
                        "JailConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-confirm-menu.yml",
                        GeneratedProcessingRoomConfirmMenuConfig.class,
                        jailMenuConfigProvider::setProcessingRoomConfirmMenuConfig,
                        "ProcessingRoomConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-list-menu.yml",
                        GeneratedProcessingRoomListMenuConfig.class,
                        jailMenuConfigProvider::setProcessingRoomListMenuConfig,
                        "ProcessingRoomListMenuConfig"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-sentence-menu.yml",
                        GeneratedJailSentenceMenuConfig.class,
                        jailMenuConfigProvider::setJailSentenceMenuConfig,
                        "JailSentenceMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-history-menu.yml",
                        GeneratedJailHistoryMenuConfig.class,
                        jailMenuConfigProvider::setJailHistoryMenuConfig,
                        "JailHistoryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-entry-menu.yml",
                        GeneratedJailEntryMenuConfig.class,
                        jailMenuConfigProvider::setJailEntryMenuConfig,
                        "JailEntryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "bail-menu.yml",
                        GeneratedBailMenuConfig.class,
                        jailMenuConfigProvider::setBailMenuConfig,
                        "BailMenu"
                )

                // Emergency Configs
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "emergency-targeting-config.yml",
                        GeneratedEmergencyTargetingConfig.class,
                        EmergencyTargetingConfig::new,
                        config -> this.emergencyTargetingConfig = config,
                        "EmergencyTargeting"
                )

                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "emergency-detail-menu-config.yml",
                        GeneratedEmergencyDetailMenuConfig.class,
                        EmergencyDetailMenuConfig::new,
                        config -> this.emergencyDetailMenuConfig = config,
                        "EmergencyDetailMenuConfig"
                )

                // Investigation Lifecycle Configs
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-lifecycle.yml",
                        GeneratedInvestigationLifecycleConfig.class,
                        InvestigationLifecycleConfig::new,
                        config -> this.investigationLifecycleConfig = config,
                        "InvestigationLifecycle"
                )

                // Dialog Configs
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "locked-feature-notification-dialog.yml",
                        GeneratedLockedFeatureNotificationDialogConfig.class,
                        LockedFeatureNotificationDialogConfig::new,
                        config -> this.lockedFeatureNotificationDialogConfig = config,
                        "LockedFeatureNotificationDialog"
                )

                // Emergency Menus
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "emergency-reports-menu.yml",
                        GeneratedEmergencyReportsMenuConfig.class,
                        EmergencyReportsMenuConfig::new,
                        config -> this.emergencyReportsMenuConfig = config,
                        "EmergencyReportsMenu"
                )

                ;
    }


    /**
     * Points a top-level command at a subcommand of {@code /homelandsecurity}.
     *
     * @param commandName the command declared in plugin.yml
     * @param usage       the usage line shown when the shortcut is given arguments it does not take
     * @param subcommand  the subcommand path to run
     */
    private void registerShortcut(@NonNull String commandName, @NonNull String usage, @NonNull String @NonNull ... subcommand) {
        var command = getCommand(commandName);
        if (command != null) {
            command.setExecutor(new ShortcutCommand(homelandSecurityCommand, usage, subcommand));
        }
    }

    /**
     * Points a top-level command at a subcommand that takes arguments of its own, passing through
     * whatever the player types along with its completions.
     *
     * @param commandName the command declared in plugin.yml
     * @param subcommand  the subcommand path to run
     */
    private void registerForwardingShortcut(@NonNull String commandName, @NonNull String @NonNull ... subcommand) {
        var command = getCommand(commandName);
        if (command != null) {
            ShortcutCommand shortcut = new ShortcutCommand(homelandSecurityCommand, "/" + commandName, true, subcommand);
            command.setExecutor(shortcut);
            command.setTabCompleter(shortcut);
        }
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

        this.investigationScannerLocationsExtractor = new InvestigationScannerLocations(this);

        initNexoService();
        initIntegrations();

        // Create the command executor instance and keep a reference so we can
        // initialize its modules later once configs are loaded.
        homelandSecurityCommand = new HomelandSecurityCommand(this);
        registerCommands(homelandSecurityCommand);


        // Shortcuts for subcommands used often enough to deserve their own name. They run the very
        // same subcommand rather than a copy of it, so they cannot drift from it.
        registerShortcut("911", "/911 (look at the corpse)", "emergency", "submit");
        registerShortcut("cases", "/cases", "emergency", "menu");
        // Forwards arguments: /wanted is the list, /wanted create <player> opens the create dialog.
        registerForwardingShortcut("wanted", "wanted");

        FileConfiguration fileConfiguration = getConfig();
        boolean dbEnabled = fileConfiguration.getBoolean("mysql.enabled", true);

        if (!dbEnabled) {
            StyledLog.error(getComponentLogger(), "Boot",
                    "mysql.enabled is false in config.yml. HomelandSecurity requires its database and cannot run without it; disabling the plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        mojangService = democracyApi.getMojangService(this);
        StyledLog.info(getComponentLogger(), "Boot", "HomelandSecurity plugin enabled!");

        // Register listeners that don't depend on configs immediately
        ProjectileShotListener projectileShotListener = new ProjectileShotListener(fightManager, this);

        // Listeners that consult throwing plugin getters (regions, jail, brush awards) register in
        // the late batch instead, once the components they need exist.
        registerListeners(
                projectileShotListener,
                new DamageRecordListener(fightManager, projectileShotListener),
                new BatonDamageListener(this),
                new NPCInteractionListener(this),
                new CorpseInteractListener(this),
                new MinigameClueListener(this),
                new DetectiveSectionUnlockListener(this),
                new CelebrationFireworkListener(),
                new BrushableProtectionBypassListener(this),
                new BrushableChunkLoadListener(this),
                new PacketNPCDisplayListener(this)
        );

        lateInit(dbEnabled);

        saveDefaultConfig();

        getServer().getScheduler().runTask(this, () -> packetEventsAPI.init());


    }

    private void lateInit(boolean dbEnabled) {
        new BukkitRunnable() {

            @Override
            public void run() {
                // Before anything else, and strictly before crime scenes activate: scene
                // constructors snapshot the current world as the original block data, so any
                // suspicious sand a crash left behind must be swept back to its original first.
                brushableRestoreJournal.sweepOnBoot();

                regionService = new RegionServiceImp();

                // reload configs -> startDatabase (which loads investigations) -> extract scanner locations -> reload tools -> register DeathInvestigationListener
                StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Starting initialization chain...");

                // load all configs so they're ready when investigations are loaded
                reloadHomelandSecurity()
                        .thenCompose(ignored -> {
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Configs loaded, starting database...");
                            policeRegionManager = new PoliceRegionManagerImp(regionService, policeRegionsConfig, HomelandSecurity.this);

                            HomelandSecurity.this.getServer().getScheduler().runTask(HomelandSecurity.this, () ->{
                                policeRegionManager.loadAllWorlds();
                            });

                            investigationAccessHelper = new InvestigationAccessHelper(HomelandSecurity.this);

                            if (homelandSecurityCommand != null) {
                                try {
                                    homelandSecurityCommand.loadModules();
                                    StyledLog.info(getComponentLogger(), "Boot", "Command modules loaded after config initialization.");
                                } catch (Exception e) {
                                    StyledLog.error(getComponentLogger(), "Boot", "Failed to load command modules: " + e.getMessage());
                                }
                            } else {
                                StyledLog.warn(getComponentLogger(), "Boot", "HomelandSecurity command executor reference missing; command modules not loaded at this time.");
                            }

                            return startDatabase(dbEnabled);
                        })
                        .thenCompose(ignored -> {
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Database ready, activating crime scenes for open investigations...");

                            jailingManager = new JailingManagerImp(
                                    policeRegionManager,
                                    regionService,
                                    databaseBootstrap.getJailHistoryDaoRepository(),
                                    HomelandSecurity.this
                            );
                            jailingManager.load();

                            // Prices sentences off the jailing manager, so it is built right after it.
                            bailService = new BailServiceImp(HomelandSecurity.this);
                            logBailReadiness();

                            jailProcessingManager = new JailProcessingManagerImp(HomelandSecurity.this);

                            investigationLifecycleService = new InvestigationLifecycleService(HomelandSecurity.this);

                            // Steps need the investigation manager and the progress ledger, both
                            // live by this point of the chain. The murder provider is the first of
                            // its kind; future investigation types register alongside it.
                            detectiveStepManager = new DetectiveStepManagerImp(HomelandSecurity.this);
                            detectiveStepManager.registerProvider(new MurderInvestigationStepProvider(HomelandSecurity.this));
                            detectiveStepManager.start();

                            processingGuideManager = new ProcessingGuideManagerImp(HomelandSecurity.this);
                            processingGuideManager.start();

                            CompletableFuture<Void> scenesActivated = new CompletableFuture<>();

                            activateCrimeScenes(scenesActivated);

                            return scenesActivated;
                        })
                        .thenCompose(ignored -> {
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Restoring detective progress sessions...");
                            return restoreProgressSessions();
                        })
                        .thenCompose(ignored -> {
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Loading scanner locations...");
                            return investigationScannerLocationsExtractor.loadAsync();
                        })
                        .thenAccept(_ -> StyledLog.info(getComponentLogger(), "Boot", "[onEnable] InvestigationScanner locations loaded: " + investigationScannerLocationsExtractor.getLocations().size() + " locations found."))
                        .thenRun(() -> getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Initializing tools...");
                            reloadTools();
                            StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Tools initialized.");
                        }))
                        .thenRun(() -> registerListeners())
                        .thenRun(() -> armInactivityEvaluator())
                        .exceptionally(throwable -> {
                            StyledLog.error(getComponentLogger(), "Boot", "Failed during initialization: " + throwable.getMessage());
                            throwable.printStackTrace();
                            // Still try to register the listener even if something failed
                            getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
                                StyledLog.warn(getComponentLogger(), "Boot", "Attempting to initialize despite errors...");
                                try {
                                    // Try to initialize tools if InvestigationManager is ready
                                    if (isInvestigationManagerReady()) {
                                        try {
                                            reloadTools();
                                            StyledLog.info(getComponentLogger(), "Boot", "Tools initialized (with errors during init).");
                                        } catch (Exception e) {
                                            StyledLog.error(getComponentLogger(), "Boot", "Could not initialize tools: " + e.getMessage());
                                        }
                                    }
                                    // Only when the main batch never ran: a failure after it would
                                    // otherwise register a second DeathInvestigationListener and
                                    // create two investigations per death.
                                    if (!lateListenersRegistered) {
                                        registerListeners(new DeathInvestigationListener(HomelandSecurity.this));
                                        StyledLog.info(getComponentLogger(), "Boot", "DeathInvestigationListener registered (with errors during init).");
                                    }
                                } catch (Exception e) {
                                    StyledLog.error(getComponentLogger(), "Boot", "Could not register DeathInvestigationListener: " + e.getMessage());
                                }
                            });
                            return null;
                        });
            }
        }.runTaskLater(this, 5L);
    }

    private void registerListeners() {
        getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
            StyledLog.info(getComponentLogger(), "Boot", "Initialization complete, registering listeners...");
            registerListeners(
                    new DeathInvestigationListener(HomelandSecurity.this),
                    new InvestigationStatusListener(HomelandSecurity.this),
                    new InvestigationSolvedWantedListener(HomelandSecurity.this),
                    new ToolActivationListener(HomelandSecurity.this),
                    new InvestigationScannerLocationListener(HomelandSecurity.this),
                    new JailSentenceListener(HomelandSecurity.this),
                    new RestraintEscapeListener(HomelandSecurity.this),
                    new HandcuffEscapeListener(HomelandSecurity.this),
                    detectiveStepManager,
                    new JailEscapeListener(HomelandSecurity.this),
                    new FugitiveListener(HomelandSecurity.this),
                    new JailMineListener(HomelandSecurity.this),
                    new ClueBrushListener(HomelandSecurity.this),
                    new RegionListener(HomelandSecurity.this),
                    new ProcessingRoomListener(HomelandSecurity.this)
            );
            lateListenersRegistered = true;

            // Prisoners who joined between the sentence restore and this registration missed both
            // resume paths (the join listener did not exist yet); sweep them once now.
            if (jailingManager instanceof JailingManagerImp jailingManagerImp) {
                jailingManagerImp.resumeOnlineSentences();
            }
        });
    }

    /**
     * Rehydrates the persisted progress sessions of every loaded investigation.
     * <p>
     * Sessions only live in memory while the server runs, so without this a restart would reset every
     * detective's start time and the inactivity rules would give them a fresh window each boot.
     */
    private @NotNull CompletableFuture<Void> restoreProgressSessions() {
        if (investigationManager == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Only cases that can still be worked have progress worth restoring: SOLVED/COLD sessions
        // are deleted on closure, and restoring them anyway would resurrect leaked ones forever.
        var investigations = investigationManager.getInvestigations().stream()
                .filter(investigation -> investigation.getStatus() == InvestigationStatus.OPEN
                        || investigation.getStatus() == InvestigationStatus.SEARCHED)
                .toList();
        CompletableFuture<?>[] restores = investigations.stream()
                .map(investigation -> investigationProgressManager
                        .restoreSessionsForInvestigation(investigation.getUniqueIdentifier())
                        .exceptionally(throwable -> {
                            getComponentLogger().warn(Component.text()
                                    .append(Component.text("[onEnable] ", NamedTextColor.GOLD))
                                    .append(Component.text("Failed to restore progress sessions for investigation ", NamedTextColor.GRAY))
                                    .append(Component.text(investigation.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                    .append(Component.text(": " + throwable.getMessage(), NamedTextColor.RED))
                                    .build());
                            return null;
                        }))
                .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(restores)
                .thenRun(() -> getComponentLogger().info(Component.text()
                        .append(Component.text("[onEnable] ", NamedTextColor.GOLD))
                        .append(Component.text("Progress sessions restored for ", NamedTextColor.GRAY))
                        .append(Component.text(investigations.size(), NamedTextColor.GREEN))
                        .append(Component.text(" investigation(s).", NamedTextColor.GRAY))
                        .build()));
    }

    /**
     * Enables the detective inactivity sweep once every stage it depends on has completed.
     * <p>
     * Arming earlier would let a sweep run against investigations whose progress sessions had not been
     * restored yet, which reads as "nobody has touched this case" and would demote it immediately.
     */
    private void armInactivityEvaluator() {
        if (!(investigationManager instanceof InvestigationManagerImp managerImp)) {
            return;
        }

        try {
            if (getInvestigationProgressConfig().hasConflictingInactivityPeriods()) {
                getComponentLogger().warn(Component.text()
                        .append(Component.text("[onEnable] ", NamedTextColor.GOLD))
                        .append(Component.text("inactive-searched-detective-time (", NamedTextColor.GRAY))
                        .append(Component.text(getInvestigationProgressConfig().getInactiveSearchedDetectiveTime() + "h", NamedTextColor.YELLOW))
                        .append(Component.text(") is not greater than inactive-open-detective-time (", NamedTextColor.GRAY))
                        .append(Component.text(getInvestigationProgressConfig().getInactiveOpenDetectiveTime() + "h", NamedTextColor.YELLOW))
                        .append(Component.text("). Both periods are measured from the moment the detective started the case, so"
                                + " searched investigations will go cold as soon as they are searched.", NamedTextColor.GRAY))
                        .build());
            }
        } catch (IllegalStateException notLoaded) {
            getComponentLogger().warn(Component.text()
                    .append(Component.text("[onEnable] ", NamedTextColor.GOLD))
                    .append(Component.text("Investigation progress config unavailable; inactivity sweep stays idle.", NamedTextColor.GRAY))
                    .build());
            return;
        }

        managerImp.getInactivityEvaluator().arm();
        getComponentLogger().info(Component.text()
                .append(Component.text("[onEnable] ", NamedTextColor.GOLD))
                .append(Component.text("Detective inactivity sweep armed.", NamedTextColor.GREEN))
                .build());
    }

    private void activateCrimeScenes(@NotNull CompletableFuture<Void> scenesActivated) {
        getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
            try {
                int activated = 0;
                for (Investigation<?, ?> investigation : investigationManager.getInvestigations()) {
                    // Driven by the status itself rather than a hardcoded list, so the enum stays the
                    // single source of truth for which cases keep a live scene.
                    if (investigation.getStatus().requiresActiveScene()) {
                        crimeSceneManager.activateScene(investigation);
                        activated++;
                    }
                }
                StyledLog.info(getComponentLogger(), "Boot", "[onEnable] Activated " + activated + " crime scene(s) for investigations that require one.");
                scenesActivated.complete(null);
            } catch (Exception e) {
                StyledLog.error(getComponentLogger(), "Boot", "[onEnable] Failed to activate crime scenes: " + e.getMessage());
                scenesActivated.completeExceptionally(e);
            }
        });
    }

    /**
     * Reports what came back from the database once, instead of tracing each case as it is rebuilt.
     * <p>
     * The counts are read from the manager rather than from the loader: what matters is what the
     * plugin ended up holding, which is also what makes a quiet failure visible — clues that failed
     * to rebuild are missing from these totals and warned about individually.
     *
     * @param elapsedMillis how long the load took
     */
    private void logInvestigationLoadSummary(long elapsedMillis) {
        if (investigationManager == null) {
            return;
        }

        var investigations = investigationManager.getInvestigations();
        if (investigations.isEmpty()) {
            StyledLog.entry("Investigations", "No stored investigations to load")
                    .field("took", elapsedMillis + "ms")
                    .info(getComponentLogger());
            return;
        }

        int itemClues = 0;
        int totalClues = 0;
        Map<InvestigationStatus, Integer> byStatus = new EnumMap<>(InvestigationStatus.class);

        for (var investigation : investigations) {
            totalClues += investigation.getClues().size();
            itemClues += investigation.getClueManager().getCluesByType(ItemClue.class).size();
            byStatus.merge(investigation.getStatus(), 1, Integer::sum);
        }

        // Each status gets its own field, so the breakdown is colour-separated like the rest of the
        // line instead of being one opaque string.
        StyledLog.Entry entry = StyledLog.entry("Investigations", "Loaded stored investigations")
                .field("cases", investigations.size())
                .field("clues", totalClues)
                .field("items", itemClues)
                .field("took", elapsedMillis + "ms");

        for (Map.Entry<InvestigationStatus, Integer> status : byStatus.entrySet()) {
            entry.field(status.getKey().name().toLowerCase(Locale.ROOT), status.getValue());
        }

        entry.info(getComponentLogger());
    }

    private CompletableFuture<Void> startDatabase(boolean dbEnabled) {
         if (!dbEnabled) {
             StyledLog.warn(getComponentLogger(), "Boot", "MySQL is disabled via config (mysql.enabled=false). Persistence is disabled. the plugin might not work properly");
             investigationManager = new InvestigationManagerImp(this);
             return CompletableFuture.completedFuture(null);
         }

        mySQLManager = MySQLManager.fromConfig(this);
        mySQLManager.setupDatabase();
        databaseBootstrap = new DatabaseBootstrap(this);

        MurderInvestigationPersistenceService persistenceService = new MurderInvestigationPersistenceService(
                mySQLManager,
                databaseBootstrap,
                this
        );

        investigationManager = new InvestigationManagerImp(persistenceService, this);
        playerRecordManager = new PlayerRecordManagerImp(
                investigationManager,
                databaseBootstrap.getPoliceRecordDaoRepository(),
                databaseBootstrap.getCriminalRecordDaoRepository(),
                databaseBootstrap.getWantedLevelHistoryDaoRepository(),
                databaseBootstrap.getCaptureHistoryDaoRepository(),
                this
        );
        StyledLog.info(getComponentLogger(), "Boot", "InvestigationManager created with persistence support.");

        // Wire up InvestigationProgress persistence repository
        try {
            var progressRepo = new MySqlInvestigationProgressRepository(mySQLManager, databaseBootstrap);
            if (investigationProgressManager instanceof InvestigationProgressManagerImp imp) {
                imp.setProgressRepository(progressRepo);
                StyledLog.info(getComponentLogger(), "Boot", "InvestigationProgressManager configured with MySQL persistence.");
            }
        } catch (Exception ex) {
            StyledLog.warn(getComponentLogger(), "Boot", "Failed to configure InvestigationProgress persistence: " + ex.getMessage());
        }

        long[] loadStartedAt = new long[1];
        return databaseBootstrap.loadTables()
                .thenCompose(ignored -> {
                    loadStartedAt[0] = System.currentTimeMillis();
                    return persistenceService.loadAllAsync();
                })
                .thenAccept(_ -> logInvestigationLoadSummary(System.currentTimeMillis() - loadStartedAt[0]))
                .exceptionally(throwable -> {
                    StyledLog.error(getComponentLogger(), "Boot", "[startDatabase] Failed to initialize database", throwable);
                    throw new RuntimeException("Database initialization failed", throwable);
                });
    }

    @Override
    public void onDisable() {
        StyledLog.info(getComponentLogger(), "Boot", "HomelandSecurity plugin disabled!");

        // Cancel minigames before scene cleanup: the cancel path is the only one that also sweeps
        // clue items out of the detective's inventory, so none survive across the restart.
        if (minigameManager != null) {
            minigameManager.cancelAll();
        }

        // Clean up crime scenes
        if (crimeSceneManager != null) {
            crimeSceneManager.cleanupAll();
        }

        // Flush jail sentences before the database disconnects. This writes on this thread: the
        // async repository dispatches through the Bukkit scheduler, which rejects new tasks while
        // the plugin is disabling (IllegalPluginAccessException).
        if (jailingManager != null) {
            try {
                jailingManager.saveAllSentencesOnShutdown();
            } catch (Exception exception) {
                getComponentLogger().error(Component.text(
                        "Failed to flush jail sentences on shutdown: " + exception.getMessage(), NamedTextColor.RED));
            }
        }

        if(democracyApi != null){
            democracyApi.shutdown();
        }

        if (mySQLManager != null) {
            mySQLManager.disconnect();
        }

        if (packetBrushableManager != null) {
            packetBrushableManager.restoreAll();
        }

        // Last: flush the journal removes generated by the restores above.
        if (brushableRestoreJournal != null) {
            brushableRestoreJournal.close();
        }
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

    public @NotNull BrushableRestoreJournal getBrushableRestoreJournal() {
        if (brushableRestoreJournal == null) {
            throw new IllegalStateException("BrushableRestoreJournal is not initialized yet.");
        }
        return brushableRestoreJournal;
    }

    public @NotNull HelpConfig getHelpConfig() {
        if (helpConfig == null) {
            throw new IllegalStateException("HelpConfig is not initialized yet.");
        }
        return helpConfig;
    }

    @Override
    public @NotNull InvestigationManager getInvestigationManager() {
        if(investigationManager == null){
            throw new IllegalStateException("InvestigationManager is not initialized yet.");
        }
        return investigationManager;
    }

    @Override
    public @NotNull JailProcessingManager getJailProcessingManager(){
        if(jailProcessingManager == null){
            throw new IllegalStateException("JailProcessingManager is not initialized yet.");
        }
        return jailProcessingManager;
    }

    /**
     * Checks if the InvestigationManager is ready to be used.
     * @return true if the investigation manager is initialized and ready
     */
    public boolean isInvestigationManagerReady() {
        return investigationManager != null;
    }

    public boolean isPoliceRegionManagerReady(){
        return policeRegionManager != null;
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
        if (investigationScannerToolConfig == null) {
            throw new IllegalStateException("InvestigationScannerToolConfig is not initialized yet.");
        }
        return investigationScannerToolConfig;
    }

    @Override
    public @NotNull InvestigationScannerLocations getInvestigationScannerLocations() {
        if(investigationScannerLocationsExtractor == null){
            throw new IllegalStateException("InvestigationScanner locations are not loaded yet.");
        }
        return investigationScannerLocationsExtractor;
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

    public @NotNull DatabaseBootstrap getDatabaseBootstrap() {
        if (databaseBootstrap == null) {
            throw new IllegalStateException("DatabaseBootstrap is not initialized yet.");
        }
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
     * Gets the bail configuration: rate, currency and price formatting.
     *
     * @return the bail config
     */
    public @NotNull BailConfig getBailConfig() {
        if (bailConfig == null) {
            throw new IllegalStateException("BailConfig is not initialized yet.");
        }
        return bailConfig;
    }

    /**
     * Gets the service that prices and sells the remainder of a jail sentence.
     *
     * @return the bail service
     */
    public @NotNull BailService getBailService() {
        if (bailService == null) {
            throw new IllegalStateException("BailService is not initialized yet.");
        }
        return bailService;
    }

    /**
     * Gets the processing-room guide configuration.
     *
     * @return the guide config
     */
    public @NotNull ProcessingGuideConfig getProcessingGuideConfig() {
        if (processingGuideConfig == null) {
            throw new IllegalStateException("ProcessingGuideConfig is not initialized yet.");
        }
        return processingGuideConfig;
    }

    /**
     * Gets the manager guiding officers to processing rooms.
     *
     * @return the guide manager
     */
    public @NotNull ProcessingGuideManager getProcessingGuideManager() {
        if (processingGuideManager == null) {
            throw new IllegalStateException("ProcessingGuideManager is not initialized yet.");
        }
        return processingGuideManager;
    }

    /**
     * Gets the texts and cadences of the detective step system.
     *
     * @return the steps config
     */
    public @NotNull InvestigationStepsConfig getInvestigationStepsConfig() {
        if (investigationStepsConfig == null) {
            throw new IllegalStateException("InvestigationStepsConfig is not initialized yet.");
        }
        return investigationStepsConfig;
    }

    /**
     * Gets the manager walking detectives through their investigations' steps.
     *
     * @return the step manager
     */
    public @NotNull DetectiveStepManager getDetectiveStepManager() {
        if (detectiveStepManager == null) {
            throw new IllegalStateException("DetectiveStepManager is not initialized yet.");
        }
        return detectiveStepManager;
    }

    /**
     * Gets the service that takes money from players.
     * <p>
     * Never null and never throws: without Vault it is an implementation that refuses every charge,
     * so callers only ever have to handle a refusal.
     *
     * @return the economy service
     */
    public @NotNull EconomyService getEconomyService() {
        return economyService;
    }

    /**
     * Gets the service that delivers notifications to players who are offline.
     * <p>
     * Never null and never throws: without EssentialsX it is an implementation that drops the
     * message, which is what the notification pipeline did before mail was wired in.
     *
     * @return the offline message service
     */
    public @NotNull OfflineMessageService getOfflineMessageService() {
        return offlineMessageService;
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

    public @NotNull InvestigationScannerAvailableCluesMenuConfig getInvestigationScannerAvailableCluesMenuConfig() {
        if(investigationScannerAvailableCluesMenuConfig == null){
          throw new IllegalStateException("InvestigationScannerAvailableCluesMenuConfig is not initialized yet.");
        }
        return investigationScannerAvailableCluesMenuConfig;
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

    public @NotNull InvestigationProgressManager getInvestigationProgressManager() {
        if (investigationProgressManager == null) {
            throw new IllegalStateException("InvestigationProgressManager is not initialized yet.");
        }
        return investigationProgressManager;
    }

    /**
     * Gets the service that owns the investigation status transitions tied to detective assignment:
     * claiming a reported case, releasing an abandoned one and closing a searched one as cold.
     *
     * @return the investigation lifecycle service
     */
    public @NotNull InvestigationLifecycleService getInvestigationLifecycleService() {
        if (investigationLifecycleService == null) {
            throw new IllegalStateException("InvestigationLifecycleService is not initialized yet.");
        }
        return investigationLifecycleService;
    }

    /**
     * Gets the service that notifies detectives about changes to the investigations they hold.
     *
     * @return the detective notification service
     */
    public @NotNull DetectiveNotificationService getDetectiveNotificationService() {
        if (detectiveNotificationService == null) {
            throw new IllegalStateException("DetectiveNotificationService is not initialized yet.");
        }
        return detectiveNotificationService;
    }

    /**
     * Gets the detective notification message templates.
     *
     * @return the detective notification config
     */
    public @NotNull DetectiveNotificationConfig getDetectiveNotificationConfig() {
        if (detectiveNotificationConfig == null) {
            throw new IllegalStateException("DetectiveNotificationConfig is not initialized yet.");
        }
        return detectiveNotificationConfig;
    }

    /**
     * Gets the service that notifies prisoners and officers about jail sentence events.
     *
     * @return the jail notification service
     */
    public @NotNull JailNotificationService getJailNotificationService() {
        if (jailNotificationService == null) {
            throw new IllegalStateException("JailNotificationService is not initialized yet.");
        }
        return jailNotificationService;
    }

    /**
     * Gets the jailing configuration: serving-task timings and allowed jail-exit methods.
     *
     * @return the jailing config
     */
    public @NotNull JailingConfig getJailingConfig() {
        if (jailingConfig == null) {
            throw new IllegalStateException("JailingConfig is not initialized yet.");
        }
        return jailingConfig;
    }

    /**
     * Gets the jail notification message templates.
     *
     * @return the jail notification config
     */
    public @NotNull JailNotificationConfig getJailNotificationConfig() {
        if (jailNotificationConfig == null) {
            throw new IllegalStateException("JailNotificationConfig is not initialized yet.");
        }
        return jailNotificationConfig;
    }

    /**
     * Gets the jail mine configuration: which blocks reduce a sentence and by how much.
     *
     * @return the jail mine config
     */
    public @NotNull JailMineConfig getJailMineConfig() {
        if (jailMineConfig == null) {
            throw new IllegalStateException("JailMineConfig is not initialized yet.");
        }
        return jailMineConfig;
    }

    /**
     * Gets the celebration configuration played when a detective closes a case as solved.
     *
     * @return the investigation celebration config
     */
    public @NotNull InvestigationCelebrationConfig getInvestigationCelebrationConfig() {
        if (investigationCelebrationConfig == null) {
            throw new IllegalStateException("InvestigationCelebrationConfig is not initialized yet.");
        }
        return investigationCelebrationConfig;
    }

    /**
     * Gets the service that notifies players about tool events (cooldowns).
     *
     * @return the tool notification service
     */
    public @NotNull ToolNotificationService getToolNotificationService() {
        if (toolNotificationService == null) {
            throw new IllegalStateException("ToolNotificationService is not initialized yet.");
        }
        return toolNotificationService;
    }

    /**
     * Gets the tool notification message templates.
     *
     * @return the tool notification config
     */
    public @NotNull ToolNotificationConfig getToolNotificationConfig() {
        if (toolNotificationConfig == null) {
            throw new IllegalStateException("ToolNotificationConfig is not initialized yet.");
        }
        return toolNotificationConfig;
    }

    /**
     * Gets the locked feature notification dialog configuration.
     * Shows a message when a detective tries to access a feature they haven't progressed to yet.
     *
     * @return the locked feature notification dialog config
     */
    public @NotNull LockedFeatureNotificationDialogConfig getLockedFeatureNotificationDialogConfig() {
        if (lockedFeatureNotificationDialogConfig == null) {
            throw new IllegalStateException("LockedFeatureNotificationDialogConfig is not initialized yet.");
        }
        return lockedFeatureNotificationDialogConfig;
    }

    /**
     * Gets the investigation lifecycle configuration.
     * Defines parameters for investigation expiration and detective workload limits.
     *
     * @return the investigation lifecycle config
     */
    public @NotNull InvestigationLifecycleConfig getInvestigationLifecycleConfig() {
        if (investigationLifecycleConfig == null) {
            throw new IllegalStateException("InvestigationLifecycleConfig is not initialized yet.");
        }
        return investigationLifecycleConfig;
    }

    /**
     * Gets the emergency reports menu configuration.
     * Defines UI layout and business rules for investigation assignment (max tracking time, detective workload limits).
     *
     * @return the emergency reports menu config
     */
    public @NotNull EmergencyReportsMenuConfig getEmergencyReportsMenuConfig() {
        if (emergencyReportsMenuConfig == null) {
            throw new IllegalStateException("EmergencyReportsMenuConfig is not initialized yet.");
        }
        return emergencyReportsMenuConfig;
    }

    public @NotNull PoliceRegionsConfig getPoliceRegionsConfig(){
        if (policeRegionsConfig == null) {
            throw new IllegalStateException("PoliceRegionsConfig is not initialized yet.");
        }
        return policeRegionsConfig;
    }

    /**
     * Gets the registry of every plugin configuration. Populated on the first config load.
     */
    public @NotNull ConfigManager getConfigManager() {
        if (configManager == null) {
            throw new IllegalStateException("ConfigManager is not initialized yet.");
        }
        return configManager;
    }

    public @NotNull PoliceRegionFlagRegistry getPoliceRegionFlagRegister(){
        if(policeRegionFlagRegistry == null){
            throw new IllegalStateException("PoliceRegionFlagRegister is not initialized yet.");
        }

        return policeRegionFlagRegistry;
    }

    public @NotNull GeneratedWantedEntryMenuConfig getWantedEntryMenuConfig(){
        if (wantedEntryMenuConfig == null) {
            throw new IllegalStateException("WantedEntryMenuConfig is not initialized yet.");
        }
        return wantedEntryMenuConfig;
    }

    public @NotNull GeneratedWantedListMenuConfig getWantedListMenuConfig(){
        if (wantedListMenuConfig == null) {
            throw new IllegalStateException("WantedListMenuConfig is not initialized yet.");
        }
        return wantedListMenuConfig;
    }

    public @NotNull GeneratedWantedCreateMenuConfig getWantedCreateMenuConfig(){
        if (wantedCreateMenuConfig == null) {
            throw new IllegalStateException("WantedCreateMenuConfig is not initialized yet.");
        }
        return wantedCreateMenuConfig;
    }

    /**
     * Whether player records can be read yet. Without the database the manager is never built, so
     * callers that only want to refuse gracefully probe this instead of catching from the getter.
     *
     * @return true once records are available
     */
    public boolean isPlayerRecordManagerReady() {
        return playerRecordManager != null;
    }

    public @NotNull GeneratedWantedLevelHistoryMenuConfig getWantedLevelHistoryMenuConfig(){
        if(wantedLevelHistoryMenuConfig == null){
            throw new IllegalStateException("WantedLevelHistoryMenuConfig is not initialized yet.");
        }

        return wantedLevelHistoryMenuConfig;
    }

    public @NotNull GeneratedRecordInvestigationListMenuConfig getRecordInvestigationListMenuConfig(){
        if(recordInvestigationListMenuConfig == null){
            throw new IllegalStateException("RecordInvestigationListMenuConfig is not initialized yet.");
        }

        return recordInvestigationListMenuConfig;
    }

    public @NotNull EmergencyDetailMenuConfig getEmergencyDetailMenuConfig(){
        if(emergencyDetailMenuConfig == null){
            throw new IllegalStateException("EmergencyDetailMenuConfig is not initialized yet.");
        }

        return emergencyDetailMenuConfig;
    }

}
