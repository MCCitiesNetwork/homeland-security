package net.democracycraft.homelandSecurity;

import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.ChatFineNotices;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.debt.DebtCollectionListener;
import net.democracycraft.homelandSecurity.internal.service.TreasuryFineCollection;
import net.democracycraft.homelandSecurity.internal.service.UnavailableFineCollection;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.FineDebtModule;
import net.democracycraft.homelandSecurity.api.service.DirectionService;
import net.democracycraft.homelandSecurity.api.service.PermissionService;
import net.democracycraft.homelandSecurity.api.service.ProfileService;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.internal.data.config.game.DisplayConfig;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.service.*;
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
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ReplayManager;
import net.democracycraft.homelandSecurity.api.util.pathfinding.PathfindingService;
import net.democracycraft.homelandSecurity.api.util.pathfinding.SceneReachability;
import net.democracycraft.homelandSecurity.internal.data.config.game.pathfinding.PathfindingConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.CameraPathConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayCameraConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayActorPhysicsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.ReplayReconstructionConfig;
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
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.service.NexoService;
import net.democracycraft.homelandSecurity.api.service.OfflineMessageService;
import net.democracycraft.homelandSecurity.api.service.RegionService;

import java.util.List;
import org.incendo.cloud.Command;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.command.ReloadCommand;
import net.democracycraft.homelandSecurity.internal.command.HelpCommand;
import net.democracycraft.homelandSecurity.internal.command.ToolCommand;
import net.democracycraft.homelandSecurity.internal.command.ConsentCommand;
import net.democracycraft.homelandSecurity.internal.command.DebtCommand;
import net.democracycraft.homelandSecurity.internal.command.DuelCommand;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CrimeScope;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardBlame;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.Hazards;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.FightStartNotifications;
import net.democracycraft.homelandSecurity.internal.data.config.game.DuelConfig;
import net.democracycraft.homelandSecurity.internal.service.DuelManager;
import net.democracycraft.homelandSecurity.internal.command.PerformanceCommand;
import net.democracycraft.homelandSecurity.internal.command.ProcessingCommand;
import net.democracycraft.homelandSecurity.internal.command.TrackCommand;
import net.democracycraft.homelandSecurity.internal.command.StepsCommand;
import net.democracycraft.homelandSecurity.internal.command.RecordCommand;
import net.democracycraft.homelandSecurity.internal.command.ReplayCommand;
import net.democracycraft.homelandSecurity.internal.command.SearchCommand;
import net.democracycraft.homelandSecurity.internal.command.WantedCommand;
import net.democracycraft.homelandSecurity.internal.command.InvestigationCommand;
import net.democracycraft.homelandSecurity.internal.command.BailCommand;
import net.democracycraft.homelandSecurity.internal.command.SurrenderCommand;
import net.democracycraft.homelandSecurity.internal.command.SentenceCommand;
import net.democracycraft.homelandSecurity.internal.command.EmergencyCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.InvestigationAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.MinigameAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.ConfigAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.ShotsAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.ScannerAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.DebtAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.WantedAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.SentenceAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.JailAdminCommand;
import net.democracycraft.homelandSecurity.internal.command.admin.ReleaseAdminCommand;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.data.config.PluginSettings;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledResources;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.BundledYaml;
import net.democracycraft.homelandSecurity.internal.data.config.game.*;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneSettings;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolSettings;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.ScannerAnalysisConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.*;
import net.democracycraft.homelandSecurity.api.service.DetectiveStepManager;
import net.democracycraft.homelandSecurity.api.service.PlayerTrackingManager;
import net.democracycraft.homelandSecurity.api.service.ProcessingGuideManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.ProcessingGuideConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.ProcessingGuideManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillLimitManager;
import net.democracycraft.homelandSecurity.internal.gameplay.record.PlayerTrackingManagerImp;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationStepsSettings;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationStepsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.step.DetectiveStepManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.step.MurderInvestigationStepProvider;
import net.democracycraft.homelandSecurity.api.service.DetectiveNotificationService;
import net.democracycraft.homelandSecurity.api.service.JailNotificationService;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DetectiveNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.OfficerNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.PayoutNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.JailNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.ToolNotificationConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookConfig;
import net.democracycraft.homelandSecurity.internal.data.config.notification.DiscordWebhookSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.discord.DiscordWebhookListener;
import net.democracycraft.homelandSecurity.internal.service.integration.discord.HttpWebhookSender;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.api.service.ToolNotificationService;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.FugitiveListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailEscapeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailMineListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailPropertyListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.JailSentenceListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.RestraintEscapeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay.ReplayCameraSeatListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay.ReplayChunkListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay.ReplayEscapeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay.ReplayJoinListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.replay.ReplayQuitListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ReplayManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline.MurderReplayTimelineFactory;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.ReplaySessionsModule;
import net.democracycraft.homelandSecurity.internal.util.pathfinding.PatheticPathfindingServiceImp;
import net.democracycraft.homelandSecurity.internal.util.pathfinding.SceneReachabilityImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.CuffedAttackListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.HandcuffEscapeListener;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse.CorpseInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.DeathInvestigationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.InvestigationSolvedWantedListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record.KillLimitListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record.WantedGroupListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.InvestigationStatusListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.DamageRecordListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.ProjectileShotListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail.ProcessingRoomListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.NPCInteractionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.PacketNPCInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.CelebrationFireworkListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene.AsyncCrimeSceneListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.BatonDamageListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.InvestigationScannerLocationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool.ToolActivationListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushableChunkLoadListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushCompletionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushableIntegrityListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushablePacketListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.BrushableProtectionBypassListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.NPCDisplayListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.StaleNPCCleanupListener;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.BrushableRestoreJournal;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.SolvedCasePayoutListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.NewCaseBroadcastListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record.WantedAlertListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record.WantedWorldBlacklistListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.progress.DetectiveStepChangeListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuTrailCleanupListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.LockedFeatureNotificationDialogSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.LockedFeatureNotificationDialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AuditEntryMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.ClaimCaseConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.NoticeDialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.NoticeDialogSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyDetailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyReportsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency.EmergencyReportsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay.ReplaySettingsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableManagerImp;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.EmergencyTargetingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.target.OwnDeathTargetResolver;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.internal.data.config.minigame.MurderClueCaptureMinigameConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame.MinigameClueListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame.MinigameQuitListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue.ClueBrushListener;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.BailServiceImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailProcessingManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.MinigameManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.region.PoliceRegionManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.region.PoliceRegionFlagRegistry;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region.RegionAsyncStatusListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region.RegionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.scene.CrimeSceneManagerImp;
import net.democracycraft.homelandSecurity.api.service.VictimNotificationService;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseBoardMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseBoardMenuSettings;
import net.democracycraft.homelandSecurity.internal.data.config.notification.VictimNotificationConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.InvestigationSolvedVictimListener;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.ToolBootstrap;
import net.democracycraft.homelandSecurity.internal.service.integration.IntegrationResolver;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandSecuritySchemaMigrator;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.data.repository.MySqlInvestigationProgressRepository;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactoryImp;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.InvestigationScannerLocations;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.weapon.ItemBytes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import net.democracycraft.homelandSecurity.api.service.FirearmIntegration;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.HazardBlameListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.PendingWeaponHits;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.ShotIntentTicker;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentRules;
import net.democracycraft.homelandSecurity.internal.service.integration.firearms.UnavailableFirearmIntegrationImp;
import net.democracycraft.homelandSecurity.internal.service.integration.firearms.WeaponMechanicsFirearmIntegrationImp;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.sql.SQLException;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi {

    private NPCManager npcManager;

    private static HomelandSecurity instance = null;

    private InvestigationManager investigationManager;

    private ClueCollector clueCollector;

    private PacketBrushableManager packetBrushableManager;

    private BrushableRestoreJournal brushableRestoreJournal;

    private DirectionServiceImp directionService;

    private HelpConfig helpConfig;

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
    private ScannerAnalysisConfig scannerAnalysisConfig;

    private ClueSearchInitMenuSettings clueSearchInitMenuConfig;


    private InvestigationScannerMainMenuSettings investigationScannerMainMenuConfig;

    private PoliceRecordMenuSettings policeRecordMenuConfig;

    private CriminalRecordMenuSettings criminalRecordMenuConfig;

    private ToolBootstrap toolBootstrap;

    private PlayerRecordManager playerRecordManager;

    private JailProcessingManager jailProcessingManager;

    private RegionService regionService;

    private PoliceRegionManager policeRegionManager;

    private InvestigationProgressConfig investigationProgressConfig;

    private InvestigationAccessHelper investigationAccessHelper;

    private MinigameManager minigameManager;

    private MurderClueCaptureMinigameConfig murderClueCaptureMinigameConfig;

    private JailingManager jailingManager;

    private BailService bailService;

    private BailConfig bailConfig;

    private SurrenderConfig surrenderConfig;

    private WantedStarsConfig wantedStarsConfig;

    private SurrenderService surrenderService;

    private CrimeSceneManager crimeSceneManager;

    private JailMenuConfigProvider jailMenuConfigProvider;

    private ConfigManager configManager;
    private BundledYaml bundledYaml;
    private PluginSettings pluginSettings;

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
    private @NotNull PayoutService payoutService = new UnavailablePayoutServiceImp();
    private PayingGovernment payingGovernment;
    private PolicePayouts policePayouts;
    private PayoutNotificationServiceImp payoutNotificationService;
    private PayoutNotificationConfig payoutNotificationConfig;
    private PayoutsConfig payoutsConfig;
    private @NotNull FineCollectionService fineCollectionService = new UnavailableFineCollection();
    private FineDebts fineDebts;
    private FinesConfig finesConfig;
    private WantedWorldsConfig wantedWorldsConfig;
    private OfficerNotificationConfig officerNotificationConfig;
    private OfficerNotificationServiceImp officerNotificationService;

    private @NotNull OfflineMessageService offlineMessageService = new UnavailableOfflineMessageServiceImp();

    /**
     * Guns. The listener that feeds these is registered by {@link #initIntegrations()} only when
     * WeaponMechanics is present; the hand-off and the intent worker exist either way, because
     * vanilla arrows use the same worker and the damage listener is constructed with the hand-off.
     */
    private @NotNull FirearmIntegration firearmIntegration = new UnavailableFirearmIntegrationImp();
    private final PendingWeaponHits pendingWeaponHits = new PendingWeaponHits();
    private final HazardBlame hazardBlame = new HazardBlame();
    private ExecutorService shotIntentWorker;

    /** Threads for Treasury's blocking calls: a collection sweep reads one balance per online debtor. */
    private static final int TREASURY_THREADS = 2;

    /** How long a restart waits for Treasury calls already running before cutting them off. */
    private static final long TREASURY_SHUTDOWN_SECONDS = 5L;

    private ExecutorService treasuryWorker;
    private ShotIntentPipeline shotIntentPipeline;

    private CaseBoardMenuConfig caseBoardMenuConfig;
    private VictimNotificationConfig victimNotificationConfig;
    private VictimNotificationService victimNotificationService;

    private EmergencyManager emergencyManager;

    private InvestigationProgressManager investigationProgressManager;

    private EmergencyTargetingConfig emergencyTargetingConfig;

    private OwnDeathTargetResolver ownDeathTargetResolver;

    private NoticeDialogConfig noticeDialogConfig;
    private ClaimCaseConfirmMenuSettings claimCaseConfirmMenuConfig;
    private AuditEntryMenuSettings auditEntryMenuConfig;
    private AdminSearchMenuSettings adminSearchMenuConfig;
    private LockedFeatureNotificationDialogConfig lockedFeatureNotificationDialogConfig;

    private InvestigationLifecycleConfig investigationLifecycleConfig;

    private InvestigationStepsConfig investigationStepsConfig;

    private DetectiveStepManagerImp detectiveStepManager;

    private ProcessingGuideConfig processingGuideConfig;

    private ProcessingGuideManagerImp processingGuideManager;

    private PlayerTrackingConfig playerTrackingConfig;

    private PlayerTrackingManagerImp playerTrackingManager;

    private EmergencyReportsMenuConfig emergencyReportsMenuConfig;

    private EmergencyDetailMenuConfig emergencyDetailMenuConfig;


    private PoliceRegionFlagRegistry policeRegionFlagRegistry;

    private WantedLevelHistoryMenuSettings wantedLevelHistoryMenuConfig;

    private WantedEntryMenuSettings wantedEntryMenuConfig;

    private WantedListMenuSettings wantedListMenuConfig;

    private WantedCreateMenuSettings wantedCreateMenuConfig;

    private WantedChargeRemoveMenuSettings wantedChargeRemoveMenuConfig;

    private ReplaySettingsMenuSettings replaySettingsMenuConfig;

    private RecordInvestigationListMenuSettings recordInvestigationListMenuConfig;

    private RecordInvestigationEntryMenuSettings recordInvestigationEntryMenuConfig;

    private InvestigationScannerLocations investigationScannerLocationsExtractor;

    private InvestigationLifecycleService investigationLifecycleService;

    private DetectiveNotificationService detectiveNotificationService;

    private DetectiveNotificationConfig detectiveNotificationConfig;

    private JailNotificationService jailNotificationService;

    private JailingConfig jailingConfig;

    private PermissionsConfig permissionsConfig;

    private PermissionService permissionService;

    private PerformanceModeManager performanceModeManager;

    private KillLimitConfig killLimitConfig;

    private KillLimitManager killLimitManager;

    private ReplayConfig replayConfig;

    private ReplayActorPhysicsConfig replayActorPhysicsConfig;

    private ReplayReconstructionConfig replayReconstructionConfig;

    private CameraPathConfig cameraPathConfig;

    private ReplayCameraConfig replayCameraConfig;

    private PathfindingConfig pathfindingConfig;

    private ReplayManager replayManager;

    private PathfindingService pathfindingService;

    private SceneReachability sceneReachability;

    private KillConsentManager killConsentManager;

    private DuelManager duelManager;

    private CrimeScope crimeScope;

    private DuelConfig duelConfig;

    private JailNotificationConfig jailNotificationConfig;

    private DiscordWebhookConfig discordWebhookConfig;

    /** The one thread that talks to Discord. Built in onEnable, closed in onDisable. */
    private HttpWebhookSender discordWebhookSender;

    private JailMineConfig jailMineConfig;

    private InvestigationCelebrationConfig investigationCelebrationConfig;

    private ToolNotificationService toolNotificationService;

    private ToolNotificationConfig toolNotificationConfig;

    @Override
    public void onLoad() {
        instance = this;

        // WorldGuard only accepts new flags during onLoad, so the flag names are read now, before
        // the registry exists. The registry reads the same file again with everything else.
        try {
            this.policeRegionsConfig = ConfigManager.readNow(getBundledYaml(), getComponentLogger(),
                    ConfigFolder.GAME_CONFIGS.resourcePath("police-regions-config.yml"), PoliceRegionsConfig.class);
        } catch (IOException | RuntimeException unreadable) {
            StyledLog.error(getComponentLogger(), "Boot", "Could not read police-regions-config.yml during load: " + unreadable.getMessage());
        }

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
        this.directionService = new DirectionServiceImp(this);
        this.permissionService = new PermissionServiceImp(this);
        this.performanceModeManager = new PerformanceModeManager(this);
        this.killConsentManager = new KillConsentManager(this);
        this.duelManager = new DuelManager(getServer(), this::getDuelConfig, System::currentTimeMillis, EventPublisher.bukkit());
        this.crimeScope = new CrimeScope(this::isInvestigationWorld, killConsentManager::hasConsented,
                duelManager::areDuelling, policeRegionFlagRegistry::opensMurderCases);
        this.fightManager = new FightManagerImp();
        this.drivenItemClueManager = new DrivenItemClueManager(this);
        this.crimeSceneManager = new CrimeSceneManagerImp(this);
        this.minigameManager = new MinigameManagerImp();
        this.toolRegistry = new ToolRegistryImp(this);
        this.investigationMenuConfigProvider = new InvestigationMenuConfigProvider();
        this.jailMenuConfigProvider = new JailMenuConfigProvider();
    }

    public CompletableFuture<Void> reloadHomelandSecurity() {
        return reloadHomelandSecurityConfigConfig()
                .thenRun(() -> getServer().getScheduler().runTask(this, () -> {
                    // Wording is config like any other, so /hs reload has to pick it up.
                    Messages.load(this);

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
        // Treasury first: it is the only one with a government account to draw down and a ledger to
        // write the reason into. Vault can still move the money, so it takes over when Treasury is
        // absent - what is lost is the record of why, not the payout.
        IntegrationResolver integrations = new IntegrationResolver(this::isApiAvailable);

        // Treasury does database I/O on every call. It runs on threads this plugin owns rather than
        // the JVM's common pool, so onDisable can wait for a transfer in flight. Shut down there.
        treasuryWorker = Executors.newFixedThreadPool(TREASURY_THREADS, new ThreadFactory() {
            private final AtomicInteger next = new AtomicInteger(1);

            @Override
            public Thread newThread(@NotNull Runnable task) {
                Thread thread = new Thread(task, "HomelandSecurity-treasury-" + next.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        });

        switch (integrations.payoutBacking()) {
            case TREASURY -> {
                this.payoutService = new TreasuryPayoutServiceImp(this, treasuryWorker);
                StyledLog.info(getComponentLogger(), "Boot", "Treasury detected, police work will be paid out of government accounts and recorded in their ledgers.");
            }
            case VAULT -> {
                this.payoutService = new VaultPayoutServiceImp(this);
                StyledLog.info(getComponentLogger(), "Boot", "Treasury not detected, falling back to Vault for payouts. The money moves, but no ledger entry records why.");
            }
            case NONE -> {
                this.payoutService = new UnavailablePayoutServiceImp();
                StyledLog.info(getComponentLogger(), "Boot", "Neither Treasury nor Vault detected. Arrest and case payouts are off.");
            }
        }
        switch (integrations.fineCollectionBacking()) {
            case TREASURY -> this.fineCollectionService = new TreasuryFineCollection(this, treasuryWorker);
            case NONE -> {
                this.fineCollectionService = new UnavailableFineCollection();
                StyledLog.info(getComponentLogger(), "Boot", "Treasury not detected. Fines are recorded as owed, and nothing is collected until it is installed.");
            }
        }
        this.payingGovernment = new PayingGovernment(this);
        this.policePayouts = new PolicePayouts(this, EventPublisher.bukkit());
        this.payoutNotificationService = new PayoutNotificationServiceImp(this);
        this.officerNotificationService = new OfficerNotificationServiceImp(this);

        switch (integrations.economyBacking()) {
            case VAULT -> {
                this.economyService = new VaultEconomyServiceImp(this);
                StyledLog.info(getComponentLogger(), "Boot", "Vault detected, bail charges will go through the server economy.");
            }
            case NONE -> {
                this.economyService = new UnavailableEconomyServiceImp();
                StyledLog.warn(getComponentLogger(), "Boot", "Vault not detected. Bails cannot be charged and will be refused until Vault and an economy plugin are installed.");
            }
        }

        // PlayerNotifications first: it keeps a notification in the recipient's inbox until they
        // dismiss it and delivers over whichever medium they prefer, which includes Essentials mail
        // if the server has that module. Mailing directly is the older, lossier path - Essentials
        // stores plain strings - so it is only used when the hub is absent.
        // Registration can fail even when the API is there, so the preference is resolved first and
        // the outcome of actually registering decides whether the fallback is taken.
        OfflineMessageService viaNotifications =
                integrations.preferredOfflineMessageBacking() == IntegrationResolver.OfflineMessageBacking.PLAYER_NOTIFICATIONS
                        ? PlayerNotificationsOfflineMessageServiceImp.register(this)
                        : null;

        if (viaNotifications != null) {
            this.offlineMessageService = viaNotifications;
            StyledLog.info(getComponentLogger(), "Boot", "PlayerNotifications detected, notifications for offline players go to their inbox.");
        } else {
            switch (integrations.fallbackOfflineMessageBacking()) {
                case ESSENTIALS -> {
                    this.offlineMessageService = new EssentialsOfflineMessageServiceImp(this);
                    StyledLog.info(getComponentLogger(), "Boot", "PlayerNotifications not detected, falling back to EssentialsX mail for offline players.");
                }
                default -> {
                    this.offlineMessageService = new UnavailableOfflineMessageServiceImp();
                    StyledLog.warn(getComponentLogger(), "Boot", "Neither PlayerNotifications nor EssentialsX detected. Notifications for offline players will be dropped.");
                }
            }
        }

        switch (integrations.firearmBacking()) {
            case WEAPON_MECHANICS -> {
                registerWeaponMechanics();
                StyledLog.info(getComponentLogger(), "Boot", "WeaponMechanics detected, gun shots are recorded with the weapon, distance and direction, and missed shots are judged for who they were aimed at.");
            }
            case NONE -> {
                this.firearmIntegration = new UnavailableFirearmIntegrationImp();
                StyledLog.info(getComponentLogger(), "Boot", "WeaponMechanics not detected. A gun hit, if any plugin deals one, records as a melee hit with the item in hand.");
            }
        }

        if (integrations.shouldRegisterPlaceholders()) {
            registerPlaceholders();
            StyledLog.info(getComponentLogger(), "Boot", "PlaceholderAPI detected, wanted level is published as %hs_wanted_stars%, %hs_wanted_points% and %hs_wanted%.");
        } else {
            StyledLog.info(getComponentLogger(), "Boot", "PlaceholderAPI not detected. Wanted level is not published to scoreboards or tab lists.");
        }
    }

    /**
     * Registers the wanted-level expansion with PlaceholderAPI.
     * <p>
     * A method of its own, and not inlined into the branch that guards it, because the expansion
     * extends a PlaceholderAPI class: naming it is enough to make the JVM load that class, and a
     * method body is only resolved when the method is first called. Inlined, that resolution would
     * happen while {@link #initIntegrations()} is verified - on every server, including the ones
     * the guard exists for.
     * <p>
     * Nothing keeps the expansion: {@code register()} hands it to PlaceholderAPI, {@code persist()}
     * keeps it across a PlaceholderAPI reload, and it re-reads its config on every resolve, so
     * {@code /hs reload} needs no re-registration.
     */
    private void registerPlaceholders() {
        new WantedStarsPlaceholders(this).register();
    }

    /**
     * Constructs and registers the WeaponMechanics listener. A method of its own for the same
     * reason as {@link #registerPlaceholders()}: the listener's handlers name WeaponMechanics event
     * types, and registering it makes the server resolve every one of them, which must only happen
     * on a server that has them.
     */
    private void registerWeaponMechanics() {
        this.firearmIntegration = new WeaponMechanicsFirearmIntegrationImp(this, pendingWeaponHits, shotIntentPipeline);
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

    /**
     * Feeds the display texts from config.yml to {@link PlayerNames}, which every menu consults
     * when an account cannot be resolved. Missing keys keep the built-in defaults, so a config
     * file written before these keys existed still loads.
     */
    private void applyDisplayConfig(@NotNull PluginSettings settings) {
        PlayerNames.configure(
                settings.display().unknownPlayerName(),
                settings.display().noPlayersText()
        );
    }

    /**
     * Applies the console logging verbosity. Runs from both the boot path and the reload path, and
     * as early as possible in each, so the level is in force before anything is logged under it.
     */
    private void applyLoggingConfig(@NotNull PluginSettings settings) {
        StyledLog.configure(getComponentLogger(), settings.logging().level());
    }

    /**
     * Reads config.yml into {@link #pluginSettings}. A file that cannot be read keeps the settings
     * already in force - on first boot, the shipped ones - so a typo cannot take the log level or the
     * database away mid-reload.
     */
    private @NotNull PluginSettings loadPluginSettings() {
        try {
            pluginSettings = ConfigManager.readNow(getBundledYaml(), getComponentLogger(), "config.yml", PluginSettings.class);
        } catch (IOException | RuntimeException unreadable) {
            StyledLog.error(getComponentLogger(), "Boot", "Could not read config.yml: " + unreadable.getMessage());
            if (pluginSettings == null) {
                pluginSettings = PluginSettings.SHIPPED_FALLBACK;
            }
        }
        return pluginSettings;
    }

    /** The settings in config.yml, as last read. */
    public @NotNull PluginSettings getPluginSettings() {
        return pluginSettings == null ? loadPluginSettings() : pluginSettings;
    }

    private @NotNull CompletableFuture<Void> reloadHomelandSecurityConfigConfig() {
        if (configManager == null) {
            configManager = registerConfigs();
        }
        PluginSettings settings = loadPluginSettings();
        applyLoggingConfig(settings);
        applyDisplayConfig(settings);
        return configManager.reloadAll()
                .thenRun(() -> {
                    // After loading all configs, initialize the driven item clue manager
                    drivenItemClueManager.loadClues();
                });
    }

    /**
     * Registers every plugin configuration into the {@link ConfigManager}. Runs once: the manager
     * keeps the registry and drives every load and reload from it, and the admin config command
     * reads the same registry for its completions and inspections.
     */
    private @NotNull ConfigManager registerConfigs() {
        return new ConfigManager(getComponentLogger(), getBundledYaml())
                // Game Configs
                .registerTransform(
                        ConfigFolder.CLUE_COLLECTOR, "clue-collector.yml",
                        ClueCollectorConfig.class,
                        config -> new ClueCollector(this, config),
                        clueCollector -> this.clueCollector = clueCollector,
                        "ClueCollector"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "display-config.yml",
                        DisplayConfig.class,
                        config -> {
                            DisplayValues.configure(
                                    config.statusLabels(),
                                    config.statusColors(),
                                    config.deathCauseLabels(),
                                    config.yesText(),
                                    config.noText(),
                                    config.dateFormat()
                            );
                            DisplayValues.configureHazards(config.hazardLabels());
                        },
                        "Display"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "brushable-adapter-config.yml",
                        BrushableAdapterConfig.class,
                        config -> this.brushableAdapterConfig = config,
                        "BrushableAdapter"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "help-config.yml",
                        HelpConfig.class,
                        config -> this.helpConfig = config,
                        "Help"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "murder-crime-scene-config.yml",
                        MurderCrimeSceneSettings.class,
                        generated -> new MurderCrimeSceneConfig(generated, getComponentLogger()),
                        config -> this.murderCrimeSceneConfig = config,
                        "MurderCrimeScene"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "police-regions-config.yml",
                        PoliceRegionsConfig.class,
                        config -> this.policeRegionsConfig = config,
                        "PoliceRegions"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "investigation-progress.yml",
                        InvestigationProgressConfig.class,
                        config -> this.investigationProgressConfig = config,
                        "InvestigationProgress"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "detective-notifications-config.yml",
                        DetectiveNotificationConfig.class,
                        config -> this.detectiveNotificationConfig = config,
                        "DetectiveNotifications"
                )
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "case-board-menu.yml",
                        CaseBoardMenuSettings.class,
                        CaseBoardMenuConfig::new,
                        config -> this.caseBoardMenuConfig = config,
                        "CaseBoard"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "victim-notifications-config.yml",
                        VictimNotificationConfig.class,
                        config -> this.victimNotificationConfig = config,
                        "VictimNotifications"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "jail-notifications-config.yml",
                        JailNotificationConfig.class,
                        config -> this.jailNotificationConfig = config,
                        "JailNotifications"
                )
                .registerTransform(
                        ConfigFolder.NOTIFICATION_CONFIGS, "discord-webhooks-config.yml",
                        DiscordWebhookSettings.class,
                        settings -> new DiscordWebhookConfig(settings, getComponentLogger()),
                        config -> this.discordWebhookConfig = config,
                        "DiscordWebhooks"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "tool-notifications-config.yml",
                        ToolNotificationConfig.class,
                        config -> this.toolNotificationConfig = config,
                        "ToolNotifications"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "jailing-config.yml",
                        JailingConfig.class,
                        config -> this.jailingConfig = config,
                        "Jailing"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "officer-notifications-config.yml",
                        OfficerNotificationConfig.class,
                        config -> this.officerNotificationConfig = config,
                        "OfficerNotifications"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "payout-notifications-config.yml",
                        PayoutNotificationConfig.class,
                        config -> this.payoutNotificationConfig = config,
                        "PayoutNotifications"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "wanted-worlds-config.yml",
                        WantedWorldsSettings.class,
                        WantedWorldsConfig::new,
                        config -> this.wantedWorldsConfig = config,
                        "WantedWorlds"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "payouts-config.yml",
                        PayoutsConfig.class,
                        config -> this.payoutsConfig = config,
                        "Payouts"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "fines-config.yml",
                        FinesConfig.class,
                        config -> this.finesConfig = config,
                        "Fines"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "permissions.yml",
                        PermissionsConfig.class,
                        config -> this.permissionsConfig = config,
                        "Permissions"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "kill-limit-config.yml",
                        KillLimitConfig.class,
                        config -> this.killLimitConfig = config,
                        "KillLimit"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "duel-config.yml",
                        DuelConfig.class,
                        config -> this.duelConfig = config,
                        "Duel"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "replay-config.yml",
                        ReplayConfig.class,
                        config -> this.replayConfig = config,
                        "Replay"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "actor-physics.yml",
                        ReplayActorPhysicsConfig.class,
                        config -> this.replayActorPhysicsConfig = config,
                        "ReplayActorPhysics"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "reconstruction.yml",
                        ReplayReconstructionConfig.class,
                        config -> this.replayReconstructionConfig = config,
                        "ReplayReconstruction"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "camera-path.yml",
                        CameraPathConfig.class,
                        config -> this.cameraPathConfig = config,
                        "CameraPath"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "camera-config.yml",
                        ReplayCameraConfig.class,
                        config -> this.replayCameraConfig = config,
                        "ReplayCamera"
                )
                .register(
                        ConfigFolder.PATHFINDING_CONFIGS, "pathfinding-config.yml",
                        PathfindingConfig.class,
                        config -> this.pathfindingConfig = config,
                        "Pathfinding"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "jail-mine-config.yml",
                        JailMineSettings.class,
                        generated -> new JailMineConfig(generated, getComponentLogger()),
                        config -> this.jailMineConfig = config,
                        "JailMine"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "bail-config.yml",
                        BailSettings.class,
                        generated -> new BailConfig(generated, getComponentLogger()),
                        config -> this.bailConfig = config,
                        "Bail"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "surrender-config.yml",
                        SurrenderSettings.class,
                        generated -> new SurrenderConfig(generated, getComponentLogger()),
                        config -> this.surrenderConfig = config,
                        "Surrender"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "wanted-stars-config.yml",
                        WantedStarsSettings.class,
                        generated -> new WantedStarsConfig(generated, getComponentLogger()),
                        config -> this.wantedStarsConfig = config,
                        "WantedStars"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "processing-guide-config.yml",
                        ProcessingGuideConfig.class,
                        config -> this.processingGuideConfig = config,
                        "ProcessingGuide"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "player-tracking-config.yml",
                        PlayerTrackingConfig.class,
                        config -> this.playerTrackingConfig = config,
                        "PlayerTracking"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-steps-config.yml",
                        InvestigationStepsSettings.class,
                        InvestigationStepsConfig::new,
                        config -> this.investigationStepsConfig = config,
                        "InvestigationSteps"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-celebration-config.yml",
                        InvestigationCelebrationSettings.class,
                        generated -> new InvestigationCelebrationConfig(generated, getComponentLogger()),
                        config -> this.investigationCelebrationConfig = config,
                        "InvestigationCelebration"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "murder-clue-capture-minigame.yml",
                        MurderClueCaptureMinigameConfig.class,
                        config -> this.murderClueCaptureMinigameConfig = config,
                        "MurderClueCaptureMinigame"
                )

                // Investigation Menu Configs
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "weapon-attack-menu.yml",
                        WeaponAttackMenuSettings.class,
                        investigationMenuConfigProvider::setWeaponAttackMenuConfig,
                        "WeaponAttackMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-detail-menu.yml",
                        InvestigationDetailMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationDetailMenuConfig,
                        "InvestigationDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-clue-list-menu.yml",
                        InvestigationClueListMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationClueListMenuConfig,
                        "InvestigationClueListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-item-clue-menu.yml",
                        InvestigationItemClueMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationItemClueMenuConfig,
                        "InvestigationItemClueMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-corpse-clue-menu.yml",
                        InvestigationCorpseClueMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationCorpseClueMenuConfig,
                        "InvestigationCorpseClueMenu"
                )
                .register(

                        ConfigFolder.INVESTIGATION_MENUS, "investigation-suspect-list-menu.yml",
                        InvestigationSuspectListMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationSuspectListMenuConfig,
                        "InvestigationSuspectListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "suspect-detail-menu.yml",
                        SuspectDetailMenuSettings.class,
                        investigationMenuConfigProvider::setSuspectDetailMenuConfig,
                        "SuspectDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-steps-menu.yml",
                        InvestigationStepsMenuSettings.class,
                        investigationMenuConfigProvider::setInvestigationStepsMenuConfig,
                        "InvestigationStepsMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "step-detail-menu.yml",
                        StepDetailMenuSettings.class,
                        investigationMenuConfigProvider::setStepDetailMenuConfig,
                        "StepDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "murder-investigation-detail-menu.yml",
                        MurderInvestigationMenuSettings.class,
                        investigationMenuConfigProvider::setMurderInvestigationDetailMenuConfig,
                        "MurderInvestigationDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "attack-list-menu.yml",
                        AttackListMenuSettings.class,
                        investigationMenuConfigProvider::setAttackListMenuConfig,
                        "AttackListMenu"
                )

                // Tool Configs
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "handcuffs-config.yml",
                        HandCuffsSettings.class,
                        HandCuffsConfig::new,
                        config -> this.handCuffsConfig = config,
                        "HandCuffs"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "baton-config.yml",
                        BatonToolSettings.class,
                        BatonToolConfig::new,
                        config -> this.batonToolConfig = config,
                        "Baton"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "taser-config.yml",
                        TaserToolSettings.class,
                        TaserToolConfig::new,
                        config -> this.taserToolConfig = config,
                        "Taser"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "magnified-glass-config.yml",
                        MagnifiedGlassSettings.class,
                        MagnifiedGlassConfig::new,
                        config -> this.magnifiedGlassConfig = config,
                        "MagnifiedGlass"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "investigation-scanner-config.yml",
                        InvestigationScannerToolSettings.class,
                        InvestigationScannerToolConfig::new,
                        config -> this.investigationScannerToolConfig = config,
                        "InvestigationScanner"
                )
                .register(
                        ConfigFolder.TOOL_CONFIGS, "scanner-analysis-config.yml",
                        ScannerAnalysisConfig.class,
                        config -> this.scannerAnalysisConfig = config,
                        "ScannerAnalysis"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "pepperspray-config.yml",
                        PepperSprayToolSettings.class,
                        PepperSprayToolConfig::new,
                        config -> this.pepperSprayToolConfig = config,
                        "PepperSpray"
                )

                // Menu Configs
                .register(
                        ConfigFolder.MENU_CONFIGS, "clue-search-init-menu.yml",
                        ClueSearchInitMenuSettings.class,
                        config -> this.clueSearchInitMenuConfig = config,
                        "ClueSearchInitMenu"
                )
                .register(
                        ConfigFolder.MENU_CONFIGS, "investigation-scanner-main-menu.yml",
                        InvestigationScannerMainMenuSettings.class,
                        config -> this.investigationScannerMainMenuConfig = config,
                        "InvestigationScannerMainMenu"
                )

                // Record Menu Configs
                .register(
                        ConfigFolder.RECORD_MENUS, "police-record-menu.yml",
                        PoliceRecordMenuSettings.class,
                        config -> this.policeRecordMenuConfig = config,
                        "PoliceRecordMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "criminal-record-menu.yml",
                        CriminalRecordMenuSettings.class,
                        config -> this.criminalRecordMenuConfig = config,
                        "CriminalRecordMenu"
                )
                .register(ConfigFolder.RECORD_MENUS, "record-investigation-menu.yml",
                        RecordInvestigationListMenuSettings.class,
                        config -> this.recordInvestigationListMenuConfig = config,
                        "RecordInvestigationMenu")
                .register(ConfigFolder.RECORD_MENUS, "record-investigation-entry-menu.yml",
                        RecordInvestigationEntryMenuSettings.class,
                        config -> this.recordInvestigationEntryMenuConfig = config,
                        "RecordInvestigationEntryMenu")
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-level-history-menu.yml",
                        WantedLevelHistoryMenuSettings.class,
                        config -> wantedLevelHistoryMenuConfig = config,
                        "WantedLevelHistoryMenuConfig"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-entry-menu.yml",
                        WantedEntryMenuSettings.class,
                        config -> wantedEntryMenuConfig = config,
                        "WantedEntryMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-list-menu.yml",
                        WantedListMenuSettings.class,
                        config -> wantedListMenuConfig = config,
                        "WantedListMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-create-menu.yml",
                        WantedCreateMenuSettings.class,
                        config -> wantedCreateMenuConfig = config,
                        "WantedCreateMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-charge-remove-menu.yml",
                        WantedChargeRemoveMenuSettings.class,
                        config -> wantedChargeRemoveMenuConfig = config,
                        "WantedChargeRemoveMenu"
                )

                // Jail Menus
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-list-menu.yml",
                        JailListMenuSettings.class,
                        jailMenuConfigProvider::setJailListMenuConfig,
                        "JailListMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-confirm-menu.yml",
                        JailConfirmMenuSettings.class,
                        jailMenuConfigProvider::setJailConfirmMenuConfig,
                        "JailConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-confirm-menu.yml",
                        ProcessingRoomConfirmMenuSettings.class,
                        jailMenuConfigProvider::setProcessingRoomConfirmMenuConfig,
                        "ProcessingRoomConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-list-menu.yml",
                        ProcessingRoomListMenuSettings.class,
                        jailMenuConfigProvider::setProcessingRoomListMenuConfig,
                        "ProcessingRoomListMenuConfig"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-sentence-menu.yml",
                        JailSentenceMenuSettings.class,
                        jailMenuConfigProvider::setJailSentenceMenuConfig,
                        "JailSentenceMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-history-menu.yml",
                        JailHistoryMenuSettings.class,
                        jailMenuConfigProvider::setJailHistoryMenuConfig,
                        "JailHistoryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-entry-menu.yml",
                        JailEntryMenuSettings.class,
                        jailMenuConfigProvider::setJailEntryMenuConfig,
                        "JailEntryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "bail-menu.yml",
                        BailMenuSettings.class,
                        jailMenuConfigProvider::setBailMenuConfig,
                        "BailMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "surrender-confirm-menu.yml",
                        SurrenderConfirmMenuSettings.class,
                        jailMenuConfigProvider::setSurrenderConfirmMenuConfig,
                        "SurrenderConfirmMenu"
                )

                // Replay Menus
                .register(
                        ConfigFolder.REPLAY_MENUS, "replay-settings-menu.yml",
                        ReplaySettingsMenuSettings.class,
                        config -> replaySettingsMenuConfig = config,
                        "ReplaySettingsMenu"
                )

                // Emergency Configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "emergency-targeting-config.yml",
                        EmergencyTargetingConfig.class,
                        config -> this.emergencyTargetingConfig = config,
                        "EmergencyTargeting"
                )

                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "emergency-detail-menu-config.yml",
                        EmergencyDetailMenuSettings.class,
                        EmergencyDetailMenuConfig::new,
                        config -> this.emergencyDetailMenuConfig = config,
                        "EmergencyDetailMenuConfig"
                )

                // Investigation Lifecycle Configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "investigation-lifecycle.yml",
                        InvestigationLifecycleConfig.class,
                        config -> this.investigationLifecycleConfig = config,
                        "InvestigationLifecycle"
                )

                // Dialog Configs
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "claim-case-confirm-menu.yml",
                        ClaimCaseConfirmMenuSettings.class,
                        config -> this.claimCaseConfirmMenuConfig = config,
                        "ClaimCaseConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "audit-entry-menu.yml",
                        AuditEntryMenuSettings.class,
                        config -> this.auditEntryMenuConfig = config,
                        "AuditEntryMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "admin-search-menu.yml",
                        AdminSearchMenuSettings.class,
                        config -> this.adminSearchMenuConfig = config,
                        "AdminSearchMenu"
                )
                .registerTransform(
                        ConfigFolder.MENU_CONFIGS, "notice-dialog.yml",
                        NoticeDialogSettings.class,
                        NoticeDialogConfig::new,
                        config -> this.noticeDialogConfig = config,
                        "NoticeDialog"
                )
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "locked-feature-notification-dialog.yml",
                        LockedFeatureNotificationDialogSettings.class,
                        LockedFeatureNotificationDialogConfig::new,
                        config -> this.lockedFeatureNotificationDialogConfig = config,
                        "LockedFeatureNotificationDialog"
                )

                // Emergency Menus
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "emergency-reports-menu.yml",
                        EmergencyReportsMenuSettings.class,
                        EmergencyReportsMenuConfig::new,
                        config -> this.emergencyReportsMenuConfig = config,
                        "EmergencyReportsMenu"
                )

                ;
    }


    /**
     * Builds the Cloud command manager and registers every command with it.
     * <p>
     * Cloud sits on Paper's Brigadier, so a command declared here gets native parsing, completion
     * and error messages, and the declaration is the single source of all three. The layer this
     * replaced described each command twice - once in {@code execute} to run it and once in
     * {@code getCompletions} to suggest for it - and the two could disagree, offering an argument
     * the executor would then reject.
     * <p>
     * Realty registers the same way, so a command reads the same across both plugins.
     */
    private void registerCommands() {
        PaperCommandManager<Source> manager = PaperCommandManager
                .builder(PaperSimpleSenderMapper.simpleSenderMapper())
                .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
                .buildOnEnable(this);
        manager.brigadierManager().setNativeNumberSuggestions(true);

        Command.Builder<Source> root = manager.commandBuilder("homelandsecurity", "hs");

        // Held rather than built inline: its shortcuts must come from the same instance, which owns
        // the lazily built corpse-target resolver.
        EmergencyCommand emergency = new EmergencyCommand(this);
        WantedCommand wanted = new WantedCommand(this);
        ConsentCommand consent = new ConsentCommand(this);
        DuelCommand duel = new DuelCommand(this);
        DebtCommand debt = new DebtCommand(this);

        List<HomelandSecurityCommandBean> beans = List.of(
                new HelpCommand(this, manager),
                new ReloadCommand(this),
                new ToolCommand(this),
                new ProcessingCommand(this),
                new TrackCommand(this),
                new PerformanceCommand(this),
                consent,
                duel,
                new StepsCommand(this),
                new RecordCommand(this),
                new SearchCommand(this),
                new ReplayCommand(this),
                wanted,
                new InvestigationCommand(this),
                new BailCommand(this),
                new SurrenderCommand(this),
                new SentenceCommand(this),
                debt,
                emergency,

                new InvestigationAdminCommand(this),
                new MinigameAdminCommand(this),
                new ConfigAdminCommand(this),
                new ShotsAdminCommand(this),
                new ScannerAdminCommand(this),
                new WantedAdminCommand(this),
                new DebtAdminCommand(this),
                new SentenceAdminCommand(this),
                new JailAdminCommand(this),
                new ReleaseAdminCommand(this)
        );

        for (HomelandSecurityCommandBean bean : beans) {
            for (Command<? extends Source> command : bean.commands(root)) {
                manager.command(command);
            }
        }

        // /911, /cases and /wanted are top-level names, so they are built from their own roots
        // rather than the /hs one. They run the very handlers the subcommands do.
        for (Command<? extends Source> shortcut : emergency.shortcutCommands(manager)) {
            manager.command(shortcut);
        }
        for (Command<? extends Source> shortcut : wanted.shortcutCommands(manager)) {
            manager.command(shortcut);
        }
        for (Command<? extends Source> shortcut : consent.shortcutCommands(manager)) {
            manager.command(shortcut);
        }
        for (Command<? extends Source> shortcut : duel.shortcutCommands(manager)) {
            manager.command(shortcut);
        }
        for (Command<? extends Source> shortcut : debt.shortcutCommands(manager)) {
            manager.command(shortcut);
        }
    }

    @Override
    public void onEnable() {
        applyLoggingConfig(loadPluginSettings());

        democracyApi = DemocracyLibApi.instance(this, true);

        Messages.load(this);

        this.investigationScannerLocationsExtractor = new InvestigationScannerLocations(
                this::getDatabaseBootstrap, getComponentLogger());

        initNexoService();

        // One thread, so shots from one shooter are judged in the order they were fired and the
        // worker's cooldown state needs no locking. Shut down in onDisable.
        shotIntentWorker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "HomelandSecurity-shot-intent");
            thread.setDaemon(true);
            return thread;
        });
        shotIntentPipeline = new ShotIntentPipeline(
                () -> ShotIntentRules.from(this::getInvestigationLifecycleConfig), shotIntentWorker);

        initIntegrations();

        // Posts to Discord leave the main thread here and never come back to it.
        discordWebhookSender = new HttpWebhookSender(getComponentLogger());

        // Create the command executor instance and keep a reference so we can
        // initialize its modules later once configs are loaded.
        // Registers the parent command and its shortcuts together, since Paper hands out the
        // registrar once.
        registerCommands();

        applyDisplayConfig(getPluginSettings());
        boolean dbEnabled = getPluginSettings().mysql().enabled();

        if (!dbEnabled) {
            StyledLog.error(getComponentLogger(), "Boot",
                    "mysql.enabled is false in config.yml. HomelandSecurity requires its database and cannot run without it; disabling the plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Every profile lookup in the plugin goes through this one seam: the profile service
        // resolves Java accounts through Mojang and Bedrock (Floodgate) accounts through the
        // Geyser Global API, behind the same MojangService surface and cache.
        boolean floodgateAvailable = isApiAvailable("org.geysermc.floodgate.api.FloodgateApi")
                && getServer().getPluginManager().getPlugin("floodgate") != null;
        mojangService = new ProfileServiceImp(
                democracyApi.getMojangService(this), this, floodgateAvailable);
        if (floodgateAvailable) {
            StyledLog.info(getComponentLogger(), "Boot", "Floodgate detected, Bedrock profiles resolve through its API.");
        }
        StyledLog.info(getComponentLogger(), "Boot", "HomelandSecurity plugin enabled!");

        // Register listeners that don't depend on configs immediately
        ProjectileShotListener projectileShotListener = new ProjectileShotListener(shotIntentPipeline, Bukkit::getCurrentTick);

        // Told of every first blow between two players, by both recording paths: a hit and a miss.
        FightStartNotifications fightStartNotifications =
                new FightStartNotifications(getServer(), crimeScope, this::getInvestigationLifecycleConfig);

        // The main thread's whole share of judging missed shots: one task a tick that records what
        // the worker found, walks the arrows in flight and snapshots where everyone stands.
        getServer().getScheduler().runTaskTimer(this, new ShotIntentTicker(
                fightManager, fightStartNotifications, shotIntentPipeline, projectileShotListener, getServer(),
                this::getInvestigationLifecycleConfig, this::isMissRecordableWorld, Bukkit::getCurrentTick), 1L, 1L);

        // The recorder is told of every hit and tells the hazard rule; the listener beside it sees the
        // pulls and blasts that are not damage, and once a tick looks at whoever is in the air.
        DamageRecordListener damageRecordListener = new DamageRecordListener(
                fightManager, fightStartNotifications, projectileShotListener, pendingWeaponHits, Bukkit::getCurrentTick,
                hazardBlame, Hazards::of, this::getInvestigationLifecycleConfig);
        HazardBlameListener hazardBlameListener = new HazardBlameListener(
                getServer(), hazardBlame, damageRecordListener, this::getInvestigationLifecycleConfig, Bukkit::getCurrentTick,
                () -> ItemBytes.of(new ItemStack(Material.WIND_CHARGE)), Hazards::of);
        getServer().getScheduler().runTaskTimer(this, hazardBlameListener, 1L, 1L);

        // Warns duellists before their duel runs out, then ends it: after that a kill is a crime again.
        getServer().getScheduler().runTaskTimer(this, duelManager::tick, 20L, 20L);

        // Only touches its own map while handling events, so it belongs in the early batch: a death
        // it misses is a death its victim cannot report.
        ownDeathTargetResolver = new OwnDeathTargetResolver(this);

        // Listeners that consult throwing plugin getters (regions, jail, brush awards) register in
        // the late batch instead, once the components they need exist.
        registerListeners(
                projectileShotListener,
                damageRecordListener,
                hazardBlameListener,
                new BatonDamageListener(this),
                new NPCInteractionListener(this),
                new CorpseInteractListener(this),
                ownDeathTargetResolver,
                new MinigameClueListener(this),
                new DetectiveStepChangeListener(this),
                new SolvedCasePayoutListener(this),
                new WantedWorldBlacklistListener(this),
                new WantedAlertListener(this, EventPublisher.bukkit()),
                new NewCaseBroadcastListener(this),
                new CelebrationFireworkListener(),
                new BrushableProtectionBypassListener(this),
                new BrushableChunkLoadListener(this),
                new BrushableIntegrityListener(this),
                new BrushCompletionListener(this),
                new NPCDisplayListener(this),
                new StaleNPCCleanupListener(),
                new MenuTrailCleanupListener(),
                directionService
        );

        lateInit(dbEnabled);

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
                StyledLog.debug(getComponentLogger(), "Boot", "Starting initialization chain...");

                // load all configs so they're ready when investigations are loaded
                reloadHomelandSecurity()
                        .thenCompose(_ -> {
                            StyledLog.debug(getComponentLogger(), "Boot", "Configs loaded, starting database...");
                            policeRegionManager = new PoliceRegionManagerImp(regionService, policeRegionsConfig, HomelandSecurity.this);

                            HomelandSecurity.this.getServer().getScheduler().runTask(HomelandSecurity.this, () ->{
                                policeRegionManager.loadAllWorlds();
                            });

                            investigationAccessHelper = new InvestigationAccessHelper(HomelandSecurity.this);


                            return startDatabase(dbEnabled);
                        })
                        .thenCompose(_ -> {
                            StyledLog.debug(getComponentLogger(), "Boot", "Database ready, activating crime scenes for open investigations...");

                            jailingManager = new JailingManagerImp(
                                    policeRegionManager,
                                    regionService,
                                    databaseBootstrap.getJailHistoryDaoRepository(),
                                    databaseBootstrap.getJailInventoryDaoRepository(),
                                    HomelandSecurity.this,
                                    EventPublisher.bukkit()
                            );
                            jailingManager.load();

                            // Beside the jailing manager: a jailing levies the fines, so the debts
                            // must be held before the first one can happen.
                            fineDebts = new FineDebts(
                                    new FineDebtModule(databaseBootstrap.getFineDebtDaoRepository()),
                                    fineCollectionService,
                                    payoutService,
                                    new ChatFineNotices(getServer(), HomelandSecurity.this::getPayoutNotificationService, payoutService),
                                    EventPublisher.bukkit(),
                                    HomelandSecurity.this::getFinesConfig,
                                    player -> getServer().getPlayer(player) != null,
                                    // Dropped once disabled: a result arriving during shutdown is
                                    // left for the next boot, which resends a pending amount as is.
                                    task -> {
                                        if (isEnabled()) {
                                            getServer().getScheduler().runTask(HomelandSecurity.this, task);
                                        }
                                    },
                                    System::currentTimeMillis,
                                    getComponentLogger());
                            fineDebts.load();
                            getServer().getScheduler().runTaskTimer(HomelandSecurity.this, fineDebts::tick, 20L, 20L);

                            // Same persistence model as sentences: rows plus elapsed time
                            // reconstruct the exact counters, so it loads beside them.
                            killLimitManager = new KillLimitManager(HomelandSecurity.this, EventPublisher.bukkit());
                            killLimitManager.load();

                            // Prices sentences off the jailing manager, so it is built right after it.
                            bailService = new BailServiceImp(HomelandSecurity.this, EventPublisher.bukkit());
                            logBailReadiness();

                            // Same reason: a surrender is priced from the jailing manager's rates
                            // and books through its jailPlayer.
                            surrenderService = new SurrenderService(HomelandSecurity.this, EventPublisher.bukkit());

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

                            playerTrackingManager = new PlayerTrackingManagerImp(HomelandSecurity.this);
                            playerTrackingManager.start();

                            // Replays need the investigations and the database, both live here.
                            // The manager takes the murder factory by its interface, so a future
                            // investigation type is one more factory beside it, not a rewrite.
                            pathfindingService = new PatheticPathfindingServiceImp(HomelandSecurity.this);

                            // Built beside the pathfinder because it walks the same world: the clue
                            // search asks it, before the detective may search, whether every clue it
                            // just buried can actually be walked to.
                            sceneReachability = new SceneReachabilityImp(HomelandSecurity.this);

                            replayManager = new ReplayManagerImp(
                                    HomelandSecurity.this,
                                    HomelandSecurity.this::getReplayConfig,
                                    new ReplaySessionsModule(databaseBootstrap.getReplaySessionDaoRepository()),
                                    new MurderReplayTimelineFactory(
                                            HomelandSecurity.this::getReplayConfig,
                                            HomelandSecurity.this::getReplayReconstructionConfig,
                                            pathfindingService));

                            CompletableFuture<Void> scenesActivated = new CompletableFuture<>();

                            activateCrimeScenes(scenesActivated);

                            return scenesActivated;
                        })
                        .thenCompose(_ -> {
                            StyledLog.debug(getComponentLogger(), "Boot", "Restoring detective progress sessions...");
                            return restoreProgressSessions();
                        })
                        .thenCompose(_ -> {
                            StyledLog.debug(getComponentLogger(), "Boot", "Loading scanner locations...");
                            return investigationScannerLocationsExtractor.loadAsync();
                        })
                        .thenAccept(_ -> StyledLog.debug(getComponentLogger(), "Boot", "Scanner locations loaded: " + investigationScannerLocationsExtractor.getLocations().size() + " locations found."))
                        .thenRun(() -> getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
                            StyledLog.debug(getComponentLogger(), "Boot", "Initializing tools...");
                            reloadTools();
                            StyledLog.debug(getComponentLogger(), "Boot", "Tools initialized.");
                        }))
                        .thenRun(() -> registerListeners())
                        .thenRun(() -> armInactivityEvaluator())
                        .exceptionally(throwable -> {
                            StyledLog.error(getComponentLogger(), "Boot", "Failed during initialization: " + throwable.getMessage(), throwable);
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
            StyledLog.debug(getComponentLogger(), "Boot", "Initialization complete, registering listeners...");
            registerListeners(
                    new DeathInvestigationListener(HomelandSecurity.this),
                    new InvestigationStatusListener(HomelandSecurity.this),
                    new InvestigationSolvedWantedListener(HomelandSecurity.this),
                    new WantedGroupListener(HomelandSecurity.this),
                    new KillLimitListener(HomelandSecurity.this),
                    new MinigameQuitListener(HomelandSecurity.this),
                    performanceModeManager,
                    killConsentManager,
                    duelManager,
                    new InvestigationSolvedVictimListener(HomelandSecurity.this),
                    new ToolActivationListener(HomelandSecurity.this),
                    new InvestigationScannerLocationListener(HomelandSecurity.this),
                    new JailSentenceListener(HomelandSecurity.this),
                    new DebtCollectionListener(HomelandSecurity.this::getFineDebts),
                    new RestraintEscapeListener(HomelandSecurity.this),
                    new HandcuffEscapeListener(HomelandSecurity.this),
                    new CuffedAttackListener(HomelandSecurity.this),
                    new ReplayEscapeListener(HomelandSecurity.this),
                    new ReplayQuitListener(HomelandSecurity.this),
                    new ReplayJoinListener(HomelandSecurity.this),
                    new ReplayChunkListener(HomelandSecurity.this),
                    new ReplayCameraSeatListener(HomelandSecurity.this),
                    detectiveStepManager,
                    new JailEscapeListener(HomelandSecurity.this),
                    new FugitiveListener(HomelandSecurity.this),
                    new JailMineListener(HomelandSecurity.this),
                    new JailPropertyListener(HomelandSecurity.this),
                    new ClueBrushListener(HomelandSecurity.this),
                    new RegionListener(HomelandSecurity.this),
                    new ProcessingRoomListener(HomelandSecurity.this, EventPublisher.bukkit()),
                    new DiscordWebhookListener(HomelandSecurity.this::getDiscordWebhookConfig, discordWebhookSender)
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
                            StyledLog.entry("Progress", "Failed to restore progress sessions for an investigation")
                                    .field("case", investigation.getUniqueIdentifier())
                                    .field("cause", throwable.getMessage())
                                    .warn(getComponentLogger());
                            return null;
                        }))
                .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(restores)
                .thenRun(() -> StyledLog.entry("Progress", "Progress sessions restored")
                        .field("cases", investigations.size())
                        .debug(getComponentLogger()));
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
                StyledLog.entry("Investigations",
                                "inactive-searched-detective-time is not greater than inactive-open-detective-time."
                                        + " Both periods are measured from the moment the detective started the case, so"
                                        + " searched investigations will go cold as soon as they are searched.")
                        .field("searched", getInvestigationProgressConfig().inactiveSearchedDetectiveTime() + "h")
                        .field("open", getInvestigationProgressConfig().inactiveOpenDetectiveTime() + "h")
                        .warn(getComponentLogger());
            }
        } catch (IllegalStateException notLoaded) {
            StyledLog.warn(getComponentLogger(), "Investigations",
                    "Investigation progress config unavailable; inactivity sweep stays idle.");
            return;
        }

        managerImp.getInactivityEvaluator().arm();
        StyledLog.debug(getComponentLogger(), "Investigations", "Detective inactivity sweep armed.");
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
                    // No else branch: corpse NPCs are built lazily by the first scene spawn, so a
                    // case whose status keeps no scene never puts a body into the world at all.
                }
                StyledLog.debug(getComponentLogger(), "Boot", "Activated " + activated + " crime scene(s) for investigations that require one.");
                scenesActivated.complete(null);
            } catch (Exception e) {
                StyledLog.error(getComponentLogger(), "Boot", "Failed to activate crime scenes: " + e.getMessage());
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

    /**
     * Brings the schema up to date before anything reads or writes a table.
     * <p>
     * Blocking on purpose, and placed after {@code setupDatabase} - which creates the schema - and
     * before {@link DatabaseBootstrap}, which creates the tables. {@code CREATE TABLE IF NOT EXISTS}
     * does nothing to a table that already exists, so this is the only place a change to an existing
     * table can be applied.
     * <p>
     * A failure here stops the boot. A plugin running against a schema it was not built for writes
     * wrong data quietly, which is worse than not starting.
     */
    private void migrateSchema() {
        try {
            PluginSettings.MysqlSettings mysql = getPluginSettings().mysql();
            new HomelandSecuritySchemaMigrator().migrate(
                    mysql.host(),
                    mysql.port(),
                    mysql.database(),
                    mysql.user(),
                    mysql.password(),
                    mysql.useSsl(),
                    getLogger());
        } catch (SQLException e) {
            StyledLog.error(getComponentLogger(), "Boot", "Schema migration failed", e);
            throw new IllegalStateException("Schema migration failed", e);
        }
    }

    private CompletableFuture<Void> startDatabase(boolean dbEnabled) {
         if (!dbEnabled) {
             StyledLog.warn(getComponentLogger(), "Boot", "MySQL is disabled via config (mysql.enabled=false). Persistence is disabled. the plugin might not work properly");
             investigationManager = new InvestigationManagerImp(this);
             return CompletableFuture.completedFuture(null);
         }

        PluginSettings.MysqlSettings mysql = getPluginSettings().mysql();
        mySQLManager = MySQLManager.create(this, mysql.host(), mysql.port(), mysql.database(),
                mysql.user(), mysql.password(), mysql.useSsl());
        mySQLManager.setupDatabase();
        migrateSchema();
        databaseBootstrap = new DatabaseBootstrap(this);

        MurderInvestigationPersistenceService persistenceService = new MurderInvestigationPersistenceService(
                databaseBootstrap,
                this
        );

        investigationManager = new InvestigationManagerImp(persistenceService, this);
        playerRecordManager = new PlayerRecordManagerImp(
                investigationManager,
                databaseBootstrap.getPoliceRecordDaoRepository(),
                databaseBootstrap.getCriminalRecordDaoRepository(),
                databaseBootstrap.getWantedLevelHistoryDaoRepository(),
                this
        );
        StyledLog.debug(getComponentLogger(), "Boot", "InvestigationManager created with persistence support.");

        // Wire up InvestigationProgress persistence repository
        try {
            var progressRepo = new MySqlInvestigationProgressRepository(mySQLManager, databaseBootstrap);
            if (investigationProgressManager instanceof InvestigationProgressManagerImp imp) {
                imp.setProgressRepository(progressRepo);
                StyledLog.debug(getComponentLogger(), "Boot", "InvestigationProgressManager configured with MySQL persistence.");
            }
        } catch (Exception ex) {
            StyledLog.warn(getComponentLogger(), "Boot", "Failed to configure InvestigationProgress persistence: " + ex.getMessage());
        }

        long[] loadStartedAt = new long[1];
        return databaseBootstrap.loadTables()
                .thenCompose(_ -> {
                    loadStartedAt[0] = System.currentTimeMillis();
                    return persistenceService.loadAllAsync();
                })
                .thenAccept(_ -> logInvestigationLoadSummary(System.currentTimeMillis() - loadStartedAt[0]))
                .exceptionally(throwable -> {
                    StyledLog.error(getComponentLogger(), "Boot", "Failed to initialize database", throwable);
                    throw new RuntimeException("Database initialization failed", throwable);
                });
    }

    @Override
    public void onDisable() {
        StyledLog.info(getComponentLogger(), "Boot", "HomelandSecurity plugin disabled!");

        // The intent worker holds nothing that needs flushing: a shot it has not judged yet is a
        // miss that was never going to open a fight before the restart.
        if (shotIntentWorker != null) {
            shotIntentWorker.shutdownNow();
        }

        // A fine or payout already sent to Treasury gets a few seconds to finish, no more. One cut off
        // mid-transfer is the crash case FineDebts already recovers from: its amount was written
        // down before it was sent, and the next boot resends exactly that under the same key.
        if (treasuryWorker != null) {
            treasuryWorker.shutdown();
            try {
                if (!treasuryWorker.awaitTermination(TREASURY_SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                    StyledLog.warn(getComponentLogger(), "Boot", "Treasury calls still running after "
                            + TREASURY_SHUTDOWN_SECONDS + "s were cut off; any fine among them is resent on the next boot.");
                    treasuryWorker.shutdownNow();
                }
            } catch (InterruptedException interrupted) {
                treasuryWorker.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        // A post about the last arrest before the restart gets a few seconds to go out, no more.
        if (discordWebhookSender != null) {
            discordWebhookSender.close();
        }

        // Cancel minigames before scene cleanup: the cancel path is the only one that also sweeps
        // clue items out of the detective's inventory, so none survive across the restart.
        if (minigameManager != null) {
            minigameManager.cancelAll();
        }

        // Directions cleans its own sessions when it disables, but this plugin disabling first
        // must not leave its guidances pointing at nothing.
        if (directionService != null) {
            directionService.stopAll();
        }

        // Clean up crime scenes
        if (crimeSceneManager != null) {
            crimeSceneManager.cleanupAll();
        }

        // Restore replay viewers - gamemode and location - while the server can still move them.
        // The session rows stay behind on purpose; the join-side restore mops up any the async
        // deletes below did not reach before the database disconnected.
        if (replayManager != null) {
            try {
                replayManager.stopAll();
            } catch (Exception exception) {
                StyledLog.error(getComponentLogger(), Component.text(
                        "Failed to stop replays on shutdown: " + exception.getMessage(), NamedTextColor.RED));
            }
        }

        // Flush jail sentences before the database disconnects. This writes on this thread: the
        // async repository dispatches through the Bukkit scheduler, which rejects new tasks while
        // the plugin is disabling (IllegalPluginAccessException).
        if (jailingManager != null) {
            try {
                jailingManager.saveAllSentencesOnShutdown();
            } catch (Exception exception) {
                StyledLog.error(getComponentLogger(), Component.text(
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

    /**
     * The same instance {@link #getMojangService()} returns, under its own name: profile
     * resolution covering Java and Bedrock accounts alike.
     */
    public @NotNull ProfileService getProfileService() {
        if (!(mojangService instanceof ProfileService profileService)) {
            throw new IllegalStateException("ProfileService is not initialized yet.");
        }
        return profileService;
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

    public @NotNull DirectionService getDirectionService() {
        if (directionService == null) {
            throw new IllegalStateException("DirectionService is not initialized yet.");
        }
        return directionService;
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

    /**
     * Whether the replay manager exists yet. It is built in {@code lateInit}, after listeners
     * that consult it are already registered, so they ask this before reaching for it.
     * @return true if the replay manager is initialized and ready
     */
    public boolean isReplayManagerReady() {
        return replayManager != null;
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
    public @NotNull ClueSearchInitMenuSettings getClueSearchInitMenuConfig() {
        if (clueSearchInitMenuConfig == null) {
            throw new IllegalStateException("ClueSearchInitMenuConfig is not initialized yet.");
        }
        return clueSearchInitMenuConfig;
    }

    @Override
    public @NotNull InvestigationScannerMainMenuSettings getInvestigationScannerMainMenuConfig() {
        if (investigationScannerMainMenuConfig == null) {
            throw new IllegalStateException("InvestigationScannerMainMenuConfig is not initialized yet.");
        }
        return investigationScannerMainMenuConfig;
    }

    @Override
    public @NotNull PoliceRecordMenuSettings getPoliceRecordMenuConfig() {
        if (policeRecordMenuConfig == null) {
            throw new IllegalStateException("PoliceRecordMenuConfig is not initialized yet.");
        }
        return policeRecordMenuConfig;
    }

    @Override
    public @NotNull CriminalRecordMenuSettings getCriminalRecordMenuConfig() {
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
     * Gets the resolver that tracks which death a player may report as its victim.
     *
     * @return the own-death target resolver
     */
    public @NotNull OwnDeathTargetResolver getOwnDeathTargetResolver() {
        if (ownDeathTargetResolver == null) {
            throw new IllegalStateException("OwnDeathTargetResolver is not initialized yet.");
        }
        return ownDeathTargetResolver;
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
     * Gets the surrender configuration: whether turning yourself in is on offer, and what it costs.
     *
     * @return the surrender config
     */
    public @NotNull SurrenderConfig getSurrenderConfig() {
        if (surrenderConfig == null) {
            throw new IllegalStateException("SurrenderConfig is not initialized yet.");
        }
        return surrenderConfig;
    }

    /**
     * Gets the wanted-star configuration: how a wanted level converts to stars, and how one reads.
     *
     * @return the wanted stars config
     */
    public @NotNull WantedStarsConfig getWantedStarsConfig() {
        if (wantedStarsConfig == null) {
            throw new IllegalStateException("WantedStarsConfig is not initialized yet.");
        }
        return wantedStarsConfig;
    }

    /**
     * Gets the service that prices a surrender and books the surrendering player in.
     *
     * @return the surrender service
     */
    public @NotNull SurrenderService getSurrenderService() {
        if (surrenderService == null) {
            throw new IllegalStateException("SurrenderService is not initialized yet.");
        }
        return surrenderService;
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
     * Gets the tracking compass texts and cadences.
     *
     * @return the tracking config
     */
    public @NotNull PlayerTrackingConfig getPlayerTrackingConfig() {
        if (playerTrackingConfig == null) {
            throw new IllegalStateException("PlayerTrackingConfig is not initialized yet.");
        }
        return playerTrackingConfig;
    }

    /**
     * Gets the manager steering officers towards tracked wanted players.
     *
     * @return the tracking manager
     */
    public @NotNull PlayerTrackingManager getPlayerTrackingManager() {
        if (playerTrackingManager == null) {
            throw new IllegalStateException("PlayerTrackingManager is not initialized yet.");
        }
        return playerTrackingManager;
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
    public @NotNull MurderClueCaptureMinigameConfig getMurderClueCaptureMinigameConfig() {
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
    public @NotNull CaseBoardMenuConfig getCaseBoardMenuConfig() {
        if (caseBoardMenuConfig == null) {
            throw new IllegalStateException("CaseBoardMenuConfig is not initialized yet.");
        }
        return caseBoardMenuConfig;
    }

    public @NotNull VictimNotificationConfig getVictimNotificationConfig() {
        if (victimNotificationConfig == null) {
            throw new IllegalStateException("VictimNotificationConfig is not initialized yet.");
        }
        return victimNotificationConfig;
    }

    public @NotNull VictimNotificationService getVictimNotificationService() {
        if (victimNotificationService == null) {
            victimNotificationService = new VictimNotificationServiceImp(this);
        }
        return victimNotificationService;
    }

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
     * Pays police work out of a government treasury. Never null; without Treasury every payout is
     * {@code UNAVAILABLE} rather than a silent success.
     */
    public @NotNull PayoutService getPayoutService() {
        return payoutService;
    }

    /** Turns police work into a payout: what it is worth, who funds it, what the ledger says. */
    public @NotNull PolicePayouts getPolicePayouts() {
        if (policePayouts == null) {
            throw new IllegalStateException("PolicePayouts is not initialized yet.");
        }
        return policePayouts;
    }

    /** Resolves which government funds police work at a given place. */
    public @NotNull PayingGovernment getPayingGovernment() {
        if (payingGovernment == null) {
            throw new IllegalStateException("PayingGovernment is not initialized yet.");
        }
        return payingGovernment;
    }

    /** Delivers payout lines, with the offline mailbox fallback. */
    public @NotNull PayoutNotificationServiceImp getPayoutNotificationService() {
        if (payoutNotificationService == null) {
            throw new IllegalStateException("PayoutNotificationService is not initialized yet.");
        }
        return payoutNotificationService;
    }

    public @NotNull PayoutNotificationConfig getPayoutNotificationConfig() {
        if (payoutNotificationConfig == null) {
            throw new IllegalStateException("PayoutNotificationConfig is not initialized yet.");
        }
        return payoutNotificationConfig;
    }

    /** Broadcasts to officers on duty about who is wanted. */
    public @NotNull OfficerNotificationServiceImp getOfficerNotificationService() {
        if (officerNotificationService == null) {
            throw new IllegalStateException("OfficerNotificationService is not initialized yet.");
        }
        return officerNotificationService;
    }

    public @NotNull OfficerNotificationConfig getOfficerNotificationConfig() {
        if (officerNotificationConfig == null) {
            throw new IllegalStateException("OfficerNotificationConfig is not initialized yet.");
        }
        return officerNotificationConfig;
    }

    public @NotNull WantedWorldsConfig getWantedWorldsConfig() {
        if (wantedWorldsConfig == null) {
            throw new IllegalStateException("WantedWorldsConfig is not initialized yet.");
        }
        return wantedWorldsConfig;
    }

    /** Fines levied at jailings, and the debts left unpaid. */
    public @NotNull FineDebts getFineDebts() {
        if (fineDebts == null) {
            throw new IllegalStateException("FineDebts is not initialized yet.");
        }
        return fineDebts;
    }

    public @NotNull FineCollectionService getFineCollectionService() {
        return fineCollectionService;
    }

    public @NotNull FinesConfig getFinesConfig() {
        if (finesConfig == null) {
            throw new IllegalStateException("FinesConfig is not initialized yet.");
        }
        return finesConfig;
    }

    public @NotNull PayoutsConfig getPayoutsConfig() {
        if (payoutsConfig == null) {
            throw new IllegalStateException("PayoutsConfig is not initialized yet.");
        }
        return payoutsConfig;
    }

    /**
     * Gets the permission-group lists applied on the jailing and fugitive transitions.
     *
     * @return the permissions config
     */
    public @NotNull PermissionsConfig getPermissionsConfig() {
        if (permissionsConfig == null) {
            throw new IllegalStateException("PermissionsConfig is not initialized yet.");
        }
        return permissionsConfig;
    }

    /**
     * The LuckPerms bridge for permission and group changes on players, online or offline.
     * Always constructed; without LuckPerms every call is a quiet no-op, warned once.
     *
     * @return the permission service
     */
    public @NotNull PermissionService getPermissionService() {
        if (permissionService == null) {
            throw new IllegalStateException("PermissionService is not initialized yet.");
        }
        return permissionService;
    }

    /**
     * The per-player performance mode: scene corpses render only inside their scene while it is
     * on. Constructed with the plugin, so always present.
     *
     * @return the performance mode manager
     */
    public @NotNull PerformanceModeManager getPerformanceModeManager() {
        if (performanceModeManager == null) {
            throw new IllegalStateException("PerformanceModeManager is not initialized yet.");
        }
        return performanceModeManager;
    }

    /**
     * Gets the kill limit caps and decay periods.
     *
     * @return the kill limit config
     */
    public @NotNull KillLimitConfig getKillLimitConfig() {
        if (killLimitConfig == null) {
            throw new IllegalStateException("KillLimitConfig is not initialized yet.");
        }
        return killLimitConfig;
    }

    /**
     * Gets the kill limit counters: who may still hurt whom, and for how long the blocks hold.
     *
     * @return the kill limit manager
     */
    public @NotNull KillLimitManager getKillLimitManager() {
        if (killLimitManager == null) {
            throw new IllegalStateException("KillLimitManager is not initialized yet.");
        }
        return killLimitManager;
    }

    /**
     * Gets the replay configuration: playback cadence, speed bounds, reconstruction tuning.
     *
     * @return the replay config
     */
    public @NotNull ReplayConfig getReplayConfig() {
        if (replayConfig == null) {
            throw new IllegalStateException("ReplayConfig is not initialized yet.");
        }
        return replayConfig;
    }

    /**
     * How a replay actor's body behaves: gravity, steps, climbs, collision and look.
     *
     * @return the replay actor physics config
     */
    public @NotNull ReplayActorPhysicsConfig getReplayActorPhysicsConfig() {
        if (replayActorPhysicsConfig == null) {
            throw new IllegalStateException("ReplayActorPhysicsConfig is not initialized yet.");
        }
        return replayActorPhysicsConfig;
    }

    /**
     * What the reconstruction infers from recorded attacks, and what counts as activity.
     *
     * @return the replay reconstruction config
     */
    public @NotNull ReplayReconstructionConfig getReplayReconstructionConfig() {
        if (replayReconstructionConfig == null) {
            throw new IllegalStateException("ReplayReconstructionConfig is not initialized yet.");
        }
        return replayReconstructionConfig;
    }

    /**
     * How the replay camera ride is authored: framing, sight lines, smoothness.
     *
     * @return the camera path config
     */
    public @NotNull CameraPathConfig getCameraPathConfig() {
        if (cameraPathConfig == null) {
            throw new IllegalStateException("CameraPathConfig is not initialized yet.");
        }
        return cameraPathConfig;
    }

    /**
     * What happens to the player behind the replay camera: mode, seat rules.
     *
     * @return the replay camera config
     */
    public @NotNull ReplayCameraConfig getReplayCameraConfig() {
        if (replayCameraConfig == null) {
            throw new IllegalStateException("ReplayCameraConfig is not initialized yet.");
        }
        return replayCameraConfig;
    }

    /**
     * Budgets and reach of a walkable-route search.
     *
     * @return the pathfinding config
     */
    public @NotNull PathfindingConfig getPathfindingConfig() {
        if (pathfindingConfig == null) {
            throw new IllegalStateException("PathfindingConfig is not initialized yet.");
        }
        return pathfindingConfig;
    }

    /**
     * Gets the replay manager: every running replay and every viewer session.
     *
     * @return the replay manager
     */
    public @NotNull ReplayManager getReplayManager() {
        if (replayManager == null) {
            throw new IllegalStateException("ReplayManager is not initialized yet.");
        }
        return replayManager;
    }

    /**
     * Gets the pathfinding service replay actors walk by, so they do not stroll through walls.
     *
     * @return the pathfinding service
     */
    public @NotNull PathfindingService getPathfindingService() {
        if (pathfindingService == null) {
            throw new IllegalStateException("PathfindingService is not initialized yet.");
        }
        return pathfindingService;
    }

    /**
     * Which of a crime scene's clue spots a detective could actually walk to, so a search cannot
     * start with evidence buried somewhere unreachable.
     *
     * @return the scene reachability service
     */
    public @NotNull SceneReachability getSceneReachability() {
        if (sceneReachability == null) {
            throw new IllegalStateException("SceneReachability is not initialized yet.");
        }
        return sceneReachability;
    }

    /**
     * Who has consented to being killed, so their death opens no case.
     *
     * @return the kill consent manager
     */
    public @NotNull KillConsentManager getKillConsentManager() {
        if (killConsentManager == null) {
            throw new IllegalStateException("KillConsentManager is not initialized yet.");
        }
        return killConsentManager;
    }

    /**
     * Who is duelling whom, so a kill between two duellists opens no case.
     *
     * @return the duel manager
     */
    public @NotNull DuelManager getDuelManager() {
        if (duelManager == null) {
            throw new IllegalStateException("DuelManager is not initialized yet.");
        }
        return duelManager;
    }

    /**
     * Whether killing somebody somewhere would be a crime, asked the same way by a death, the kill
     * limit and the fight notices.
     *
     * @return the crime scope
     */
    public @NotNull CrimeScope getCrimeScope() {
        if (crimeScope == null) {
            throw new IllegalStateException("CrimeScope is not initialized yet.");
        }
        return crimeScope;
    }

    /**
     * How long duel challenges wait and duels last.
     *
     * @return the duel config
     */
    public @NotNull DuelConfig getDuelConfig() {
        if (duelConfig == null) {
            throw new IllegalStateException("DuelConfig is not initialized yet.");
        }
        return duelConfig;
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

    /** Which Discord webhooks hear about which events, and how each event reads. */
    public @NotNull DiscordWebhookConfig getDiscordWebhookConfig() {
        if (discordWebhookConfig == null) {
            throw new IllegalStateException("DiscordWebhookConfig is not initialized yet.");
        }
        return discordWebhookConfig;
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
     * @return the claim-case confirmation config, shown before a detective takes a case
     */
    public @NotNull ClaimCaseConfirmMenuSettings getClaimCaseConfirmMenuConfig() {
        if (claimCaseConfirmMenuConfig == null) {
            throw new IllegalStateException("ClaimCaseConfirmMenuConfig is not initialized yet.");
        }
        return claimCaseConfirmMenuConfig;
    }

    public @NotNull AuditEntryMenuSettings getAuditEntryMenuConfig() {
        if (auditEntryMenuConfig == null) {
            throw new IllegalStateException("AuditEntryMenuConfig is not initialized yet.");
        }
        return auditEntryMenuConfig;
    }

    public @NotNull AdminSearchMenuSettings getAdminSearchMenuConfig() {
        if (adminSearchMenuConfig == null) {
            throw new IllegalStateException("AdminSearchMenuConfig is not initialized yet.");
        }
        return adminSearchMenuConfig;
    }

    public @NotNull ScannerAnalysisConfig getScannerAnalysisConfig() {
        if (scannerAnalysisConfig == null) {
            throw new IllegalStateException("ScannerAnalysisConfig is not initialized yet.");
        }
        return scannerAnalysisConfig;
    }

    public @NotNull NoticeDialogConfig getNoticeDialogConfig() {
        if (noticeDialogConfig == null) {
            throw new IllegalStateException("NoticeDialogConfig is not initialized yet.");
        }
        return noticeDialogConfig;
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

    /** The firearms plugin being listened to, or the null object when there is none. Never null. */
    public @NotNull FirearmIntegration getFirearmIntegration() {
        return firearmIntegration;
    }

    /** The worker that judges missed shots. Built in onEnable, so not null once the plugin is enabled. */
    public @NotNull ShotIntentPipeline getShotIntentPipeline() {
        if (shotIntentPipeline == null) {
            throw new IllegalStateException("ShotIntentPipeline is not initialized yet.");
        }
        return shotIntentPipeline;
    }

    /** Whose doing a hazard is: who last knocked, pulled or launched each player. */
    public @NotNull HazardBlame getHazardBlame() {
        return hazardBlame;
    }

    /** Hits a weapon plugin has reported and the damage event has not yet consumed. */
    public @NotNull PendingWeaponHits getPendingWeaponHits() {
        return pendingWeaponHits;
    }

    /**
     * Whether a missed shot in this world is worth recording: the same worlds list the clue
     * collector uses, so a shooting range in a world that never opens a case records nothing.
     * Every world counts until that config has loaded.
     */
    private boolean isMissRecordableWorld(@NotNull UUID worldId) {
        World world = getServer().getWorld(worldId);
        return world != null && isInvestigationWorld(world);
    }

    /**
     * Whether this world may produce investigations at all. Every world counts until the clue
     * collector's config has loaded: a booting server must not swallow real deaths.
     */
    private boolean isInvestigationWorld(@NotNull World world) {
        try {
            return getClueCollector().getClueCollectorConfig().isInvestigationWorld(world);
        } catch (IllegalStateException | NullPointerException configNotLoaded) {
            return true;
        }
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
     * The shipped config files and the operator's copies of them. Built on first use rather than in
     * a field initializer: the data folder and the jar are only known once the plugin is loaded.
     */
    public @NotNull BundledYaml getBundledYaml() {
        if (bundledYaml == null) {
            bundledYaml = new BundledYaml(getDataFolder().toPath(), BundledResources.jar(getFile(), this::getResource));
        }
        return bundledYaml;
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

    public @NotNull WantedEntryMenuSettings getWantedEntryMenuConfig(){
        if (wantedEntryMenuConfig == null) {
            throw new IllegalStateException("WantedEntryMenuConfig is not initialized yet.");
        }
        return wantedEntryMenuConfig;
    }

    public @NotNull WantedListMenuSettings getWantedListMenuConfig(){
        if (wantedListMenuConfig == null) {
            throw new IllegalStateException("WantedListMenuConfig is not initialized yet.");
        }
        return wantedListMenuConfig;
    }

    public @NotNull WantedCreateMenuSettings getWantedCreateMenuConfig(){
        if (wantedCreateMenuConfig == null) {
            throw new IllegalStateException("WantedCreateMenuConfig is not initialized yet.");
        }
        return wantedCreateMenuConfig;
    }

    public @NotNull WantedChargeRemoveMenuSettings getWantedChargeRemoveMenuConfig(){
        if (wantedChargeRemoveMenuConfig == null) {
            throw new IllegalStateException("WantedChargeRemoveMenuConfig is not initialized yet.");
        }
        return wantedChargeRemoveMenuConfig;
    }

    /**
     * Gets the replay settings menu configuration, as loaded from
     * {@code menu-config/replay/replay-settings-menu.yml}. Read at dialog build time, never held:
     * {@code /hs reload} swaps the instance.
     *
     * @return the replay settings menu config
     */
    public @NotNull ReplaySettingsMenuSettings getReplaySettingsMenuConfig() {
        if (replaySettingsMenuConfig == null) {
            throw new IllegalStateException("ReplaySettingsMenuConfig is not initialized yet.");
        }
        return replaySettingsMenuConfig;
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

    public @NotNull WantedLevelHistoryMenuSettings getWantedLevelHistoryMenuConfig(){
        if(wantedLevelHistoryMenuConfig == null){
            throw new IllegalStateException("WantedLevelHistoryMenuConfig is not initialized yet.");
        }

        return wantedLevelHistoryMenuConfig;
    }

    public @NotNull RecordInvestigationListMenuSettings getRecordInvestigationListMenuConfig(){
        if(recordInvestigationListMenuConfig == null){
            throw new IllegalStateException("RecordInvestigationListMenuConfig is not initialized yet.");
        }

        return recordInvestigationListMenuConfig;
    }

    public @NotNull RecordInvestigationEntryMenuSettings getRecordInvestigationEntryMenuConfig(){
        if(recordInvestigationEntryMenuConfig == null){
            throw new IllegalStateException("RecordInvestigationEntryMenuConfig is not initialized yet.");
        }

        return recordInvestigationEntryMenuConfig;
    }

    public @NotNull EmergencyDetailMenuConfig getEmergencyDetailMenuConfig(){
        if(emergencyDetailMenuConfig == null){
            throw new IllegalStateException("EmergencyDetailMenuConfig is not initialized yet.");
        }

        return emergencyDetailMenuConfig;
    }

}
