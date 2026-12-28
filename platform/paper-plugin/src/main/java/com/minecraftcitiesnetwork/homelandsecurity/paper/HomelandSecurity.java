package com.minecraftcitiesnetwork.homelandsecurity.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.minecraftcitiesnetwork.homelandsecurity.admin.AdminHost;
import com.minecraftcitiesnetwork.homelandsecurity.admin.AdminToolsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.admin.MinigameListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.admin.RemoveScannerConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ScannerListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ShotsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.HomelandSecurityApi;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.ProcessingGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FirearmIntegration;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailProcessingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.nexo.NexoService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.ToolNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.VictimNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.PathfindingService;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.SceneReachability;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandTreeHost;
import com.minecraftcitiesnetwork.homelandsecurity.command.HelpSettings;
import com.minecraftcitiesnetwork.homelandsecurity.command.HomelandSecurityCommands;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigFolder;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigHost;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledResources;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.BundledYaml;
import com.minecraftcitiesnetwork.homelandsecurity.database.DatabaseMappers;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandSecuritySchemaMigrator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.LockedFeatureNotificationDialogSettings;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuTrailCleanupListener;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelChallengeMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelHost;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelListener;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelManager;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelSettings;
import com.minecraftcitiesnetwork.homelandsecurity.duel.IncomingDuelMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PayingGovernment;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PayoutsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PolicePayouts;
import com.minecraftcitiesnetwork.homelandsecurity.economy.TreasuryFineCollection;
import com.minecraftcitiesnetwork.homelandsecurity.economy.TreasuryPayoutServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.economy.UnavailableEconomyServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.economy.UnavailablePayoutServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.economy.VaultEconomyServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.economy.VaultPayoutServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyCallsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyHost;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyTargetingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.OwnDeathListener;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.OwnDeathTargetResolver;
import com.minecraftcitiesnetwork.homelandsecurity.fine.ChatFineNotices;
import com.minecraftcitiesnetwork.homelandsecurity.fine.DebtCollectionListener;
import com.minecraftcitiesnetwork.homelandsecurity.fine.DebtDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineCollectionService;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtModule;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineHost;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FinesSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.MyDebtsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.OutstandingDebtsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.PayAllConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.PlayerDebtsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.fine.UnavailableFineCollection;
import com.minecraftcitiesnetwork.homelandsecurity.guide.DirectionListener;
import com.minecraftcitiesnetwork.homelandsecurity.guide.DirectionServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import com.minecraftcitiesnetwork.homelandsecurity.home.HomeHost;
import com.minecraftcitiesnetwork.homelandsecurity.home.HomeMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.integration.IntegrationResolver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseTeardown;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.DeathInvestigationListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationStatusListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationFactoryImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.NewCaseBroadcastListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.CaseAdminCluesMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.CaseAdminMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.DeleteCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.RemoveDetectiveConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.SetProgressMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CrimeScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenuConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.BrushCompletionListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.BrushableChunkLoadListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.BrushableIntegrityListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.BrushablePacketListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.BrushableProtectionBypassListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueBrushListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueCollector;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueSearchInitMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemLossListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueTakeBacks;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.LostClueItems;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.BrushableAdapterSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.BrushableRestoreJournal;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.PacketBrushableManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.CorpseInteractListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.AttackListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.DropCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationClueListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationCorpseClueMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationItemClueMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationSuspectListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.MurderInvestigationMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.SuspectDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.WeaponAttackMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.BlockKillListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.DamageRecordListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightRecorder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.JudgedHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.SetOffBlasts;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PlayerLives;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.DroppedBlocks;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightBars;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightLimits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightOverListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightOverNotices;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightStartNotifications;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.HazardBlameListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.LastingHarmListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.LawfulHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.ProjectileShotListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.ProjectileShots;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.ShotIntentTicker;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms.UnavailableFirearmIntegrationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms.WeaponMechanicsFirearmIntegrationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.ItemBytes;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardBlame;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.Hazards;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.LastingHarm;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.ClaimCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.DetectiveStepChangeListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.MySqlInvestigationProgressRepository;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearchMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.CelebrationFireworkListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationCelebrationConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationCelebrationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationSolvedVictimListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationSolvedWantedListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.SolvedCasePayoutListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.DetectiveStepListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.DetectiveStepManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.MurderInvestigationStepProvider;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.StepDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailSentenceListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailSentenceMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailConfig;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.JailEscapeListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.RestraintEscapeListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailPropertyListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.mine.JailMineConfig;
import com.minecraftcitiesnetwork.homelandsecurity.jail.mine.JailMineListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.mine.JailMineSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.JailProcessingManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingGuideManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingRoomConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingRoomListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingRoomListener;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfig;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderService;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderSettings;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitListener;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitManager;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitSettings;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MinigameClueListener;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MinigameManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MinigameQuitListener;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MurderClueCaptureMinigameSettings;
import com.minecraftcitiesnetwork.homelandsecurity.nexo.MockNexoServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.nexo.NexoServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.EssentialsOfflineMessageServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.PayoutNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.PayoutNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.PlayerNotificationsOfflineMessageServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.ToolNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.ToolNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.UnavailableOfflineMessageServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.VictimNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.VictimNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookConfig;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookListener;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.DiscordWebhookSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.discord.HttpWebhookSender;
import com.minecraftcitiesnetwork.homelandsecurity.npc.ClueCollectorSettings;
import com.minecraftcitiesnetwork.homelandsecurity.npc.NPCDisplayListener;
import com.minecraftcitiesnetwork.homelandsecurity.npc.NPCInteractionListener;
import com.minecraftcitiesnetwork.homelandsecurity.npc.NPCManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.npc.PacketNPCInteractListener;
import com.minecraftcitiesnetwork.homelandsecurity.npc.StaleNPCCleanupListener;
import com.minecraftcitiesnetwork.homelandsecurity.pathfinding.PatheticPathfindingServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.pathfinding.PathfindingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.pathfinding.SceneReachabilityImp;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.profile.AccountLookups;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameSource;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NamebookNameSource;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PaperProfileNameSource;
import com.minecraftcitiesnetwork.homelandsecurity.profile.ProfileServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.MyStatusMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.PlayerRecordManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.record.PoliceRecordMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordInvestigationEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordInvestigationListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.CaseAuditor;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.AdjustSentenceMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerActionConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileCasesMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerLookupMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.DeleteVoidedCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidStore;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoids;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.ReinstateVoidConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidChargeConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidHeadingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.DeleteChargeConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.VictimNoteConversion;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedAlertListener;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedGroupListener;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedStarsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedStarsPlaceholders;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedStarsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedWorldBlacklistListener;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedWorldsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedWorldsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionFlagRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.region.RegionAsyncStatusListener;
import com.minecraftcitiesnetwork.homelandsecurity.region.RegionListener;
import com.minecraftcitiesnetwork.homelandsecurity.region.RegionServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCameraSeatListener;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCameraSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayChunkListener;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayEscapeListener;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayHost;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayJoinListener;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayQuitListener;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayReconstructionSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySessionsModule;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettingsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.MurderReplayTimelineFactory;
import com.minecraftcitiesnetwork.homelandsecurity.scene.AsyncCrimeSceneListener;
import com.minecraftcitiesnetwork.homelandsecurity.scene.CrimeSceneManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.scene.MurderCrimeSceneConfig;
import com.minecraftcitiesnetwork.homelandsecurity.scene.MurderCrimeSceneSettings;
import com.minecraftcitiesnetwork.homelandsecurity.scene.SceneHost;
import com.minecraftcitiesnetwork.homelandsecurity.settings.KillConsentListener;
import com.minecraftcitiesnetwork.homelandsecurity.settings.KillConsentManager;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeListener;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import com.minecraftcitiesnetwork.homelandsecurity.settings.SettingsHost;
import com.minecraftcitiesnetwork.homelandsecurity.settings.SettingsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.DisplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.FlashingActionBar;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.tool.CuffedAttackListener;
import com.minecraftcitiesnetwork.homelandsecurity.tool.HandcuffEscapeListener;
import com.minecraftcitiesnetwork.homelandsecurity.tool.InvestigationScannerLocationListener;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolActivationListener;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolBootstrap;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolRegistryImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.InvestigationScannerToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.InvestigationScannerToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.ScannerAnalysisSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerMainMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi,
        AdminHost,
        CommandHost,
        CommandTreeHost,
        ConfigHost,
        DialogHost,
        DuelHost,
        EmergencyHost,
        FineHost,
        HomeHost,
        InvestigationHost,
        JailHost,
        RecordHost,
        ReplayHost,
        SceneHost,
        SettingsHost,
        ToolHost {

    private final @NotNull NPCManager npcManager = new NPCManagerImp();

    private static @Nullable HomelandSecurity instanceOrNull = null;

    private @Nullable InvestigationManagerImp investigationManagerOrNull;

    private final @NotNull AtomicReference<ClueCollector> clueCollector = new AtomicReference<>();

    private @Nullable PacketBrushableManager packetBrushableManagerOrNull;

    private @Nullable BrushableRestoreJournal brushableRestoreJournalOrNull;

    private @Nullable DirectionServiceImp directionServiceOrNull;

    private final @NotNull AtomicReference<HelpSettings> helpConfig = new AtomicReference<>();

    private @Nullable ProfileServiceImp profileServiceOrNull;

    /** Who names a Java player this server has never seen. Chosen in {@link #initIntegrations()}. */
    private @Nullable NameSource javaNameSource;

    private @Nullable PacketEventsAPI<?> packetEventsAPIOrNull;
    /** Every packet listener this plugin registered, handed back to packetevents on disable. */
    private final @NotNull List<PacketListenerAbstract> packetListeners = new ArrayList<>();

    private @Nullable HomelandDatabase homelandDatabaseOrNull;


    private @Nullable FightManager fightManagerOrNull;

    private @Nullable MurderInvestigationFactory murderInvestigationFactoryOrNull;


    private @Nullable DrivenItemClueManager drivenItemClueManagerOrNull;

    private final @NotNull AtomicReference<BrushableAdapterSettings> brushableAdapterConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<MurderCrimeSceneConfig> murderCrimeSceneConfig = new AtomicReference<>();

    private @Nullable ToolRegistry toolRegistryOrNull;

    private @Nullable InvestigationMenuConfigProvider investigationMenuConfigProviderOrNull;

    private final @NotNull AtomicReference<HandCuffsConfig> handCuffsConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<BatonToolConfig> batonToolConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<TaserToolConfig> taserToolConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<MagnifiedGlassConfig> magnifiedGlassConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<InvestigationScannerToolConfig> investigationScannerToolConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<ScannerAnalysisSettings> scannerAnalysisConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ClueSearchInitMenuSettings> clueSearchInitMenuConfig = new AtomicReference<>();


    private final @NotNull AtomicReference<InvestigationScannerMainMenuSettings> investigationScannerMainMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PoliceRecordMenuSettings> policeRecordMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<CriminalRecordMenuSettings> criminalRecordMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<MyStatusMenuSettings> myStatusMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<HomeMenuSettings> homeMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<DuelChallengeMenuSettings> duelChallengeMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<IncomingDuelMenuSettings> incomingDuelMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<SettingsMenuSettings> settingsMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<AdminToolsMenuSettings> adminToolsMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<ScannerListMenuSettings> scannerListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<RemoveScannerConfirmMenuSettings> removeScannerConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<MinigameListMenuSettings> minigameListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<ShotsMenuSettings> shotsMenuConfig = new AtomicReference<>();

    private @Nullable ToolBootstrap toolBootstrap;

    private @Nullable PlayerRecordManager playerRecordManagerOrNull;

    private @Nullable JailProcessingManager jailProcessingManagerOrNull;

    private @Nullable RegionService regionServiceOrNull;

    private @Nullable PoliceRegionManager policeRegionManagerOrNull;

    private final @NotNull AtomicReference<InvestigationProgressSettings> investigationProgressConfig = new AtomicReference<>();

    private @Nullable InvestigationAccessHelper investigationAccessHelperOrNull;

    private @Nullable MinigameManager minigameManagerOrNull;

    private final @NotNull AtomicReference<MurderClueCaptureMinigameSettings> murderClueCaptureMinigameConfig = new AtomicReference<>();

    private @Nullable JailingManager jailingManagerOrNull;
    /**
     * The jail, once its history has loaded, which every criminal record read waits for: players join
     * while the cases are still loading. Fails when the boot fails before the jail is built, so that no
     * read waits for ever.
     */
    private final @NotNull CompletableFuture<JailingManager> jailHistoryLoaded = new CompletableFuture<>();

    private @Nullable BailService bailServiceOrNull;

    private final @NotNull AtomicReference<BailConfig> bailConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<SurrenderConfig> surrenderConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<WantedStarsConfig> wantedStarsConfig = new AtomicReference<>();

    private @Nullable SurrenderService surrenderServiceOrNull;

    private @Nullable CrimeSceneManager crimeSceneManagerOrNull;

    private @Nullable JailMenuConfigProvider jailMenuConfigProviderOrNull;

    private @Nullable ConfigManager configManagerOrNull;
    private @Nullable BundledYaml bundledYamlOrNull;
    private final @NotNull AtomicReference<PluginSettings> pluginSettings = new AtomicReference<>();

    /** Why onLoad could not read a file it needs, so onEnable stops before it registers anything. */
    private @Nullable String earlyReadFailure;

    /** Set once the late listener batch registered; the init-failure fallback checks it (see D15). */
    private volatile boolean lateListenersRegistered;
    /** Whether a boot step queued for the main thread failed: the api is then not registered. */
    private volatile boolean lateBootFailed;

    /** How often every online prisoner is checked for an escape no crossing marked: twenty seconds. */
    private static final long FUGITIVE_SWEEP_TICKS = 400L;

    private final @NotNull AtomicReference<PoliceRegionsSettings> policeRegionsConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PepperSprayToolConfig> pepperSprayToolConfig = new AtomicReference<>();

    private @Nullable NexoService nexoServiceOrNull;

    /**
     * Soft-dependency integrations. Unlike every other component these start out on a working
     * fallback instead of null, because they sit at the tail of the notification and payment paths:
     * a getter that threw there would turn a missing optional plugin into a failure inside an
     * unrelated feature. {@link #initIntegrations()} swaps in the real backends when they exist.
     */
    private @NotNull EconomyService economyService = new UnavailableEconomyServiceImp();
    private @NotNull PayoutService payoutService = new UnavailablePayoutServiceImp();
    private @Nullable PayingGovernment payingGovernmentOrNull;
    private @Nullable PolicePayouts policePayoutsOrNull;
    private @Nullable PayoutNotificationServiceImp payoutNotificationServiceOrNull;
    private final @NotNull AtomicReference<PayoutNotificationSettings> payoutNotificationConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<PayoutsSettings> payoutsConfig = new AtomicReference<>();
    private @NotNull FineCollectionService fineCollectionService = new UnavailableFineCollection();
    private @Nullable FineDebts fineDebtsOrNull;
    private @Nullable MurderInvestigationPersistenceService murderInvestigationPersistenceOrNull;
    private @Nullable RecordVoidStore recordVoidStore;
    private @Nullable RecordVoids recordVoids;
    private @Nullable RecordVoider recordVoider;
    private @Nullable CaseRecordEraser caseRecordEraser;
    private final @NotNull AtomicReference<VoidedListMenuSettings> voidedListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<VoidHeadingSettings> voidHeadingConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<VoidDetailMenuSettings> voidDetailMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<ReinstateVoidConfirmMenuSettings> reinstateVoidConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<DeleteVoidedCaseConfirmMenuSettings> deleteVoidedCaseConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<FinesSettings> finesConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<WantedWorldsConfig> wantedWorldsConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<OfficerNotificationSettings> officerNotificationConfig = new AtomicReference<>();
    private @Nullable OfficerNotificationServiceImp officerNotificationServiceOrNull;

    private @NotNull OfflineMessageService offlineMessageService = new UnavailableOfflineMessageServiceImp();

    /**
     * Guns. The listener that feeds these is registered by {@link #initIntegrations()} only when
     * WeaponMechanics is present; the hand-off and the intent worker exist either way, because
     * vanilla arrows use the same worker and the damage listener is constructed with the hand-off.
     */
    private @NotNull FirearmIntegration firearmIntegration = new UnavailableFirearmIntegrationImp();
    private final @NotNull PendingWeaponHits pendingWeaponHits = new PendingWeaponHits(Bukkit::isPrimaryThread);

    /** The one place an attack is written. Built with the listeners. */
    private @Nullable FightRecorder fightRecorderOrNull;
    private final @NotNull HazardBlame hazardBlame = new HazardBlame();
    private final @NotNull LastingHarm lastingHarm = new LastingHarm();
    private @Nullable ExecutorService shotIntentWorker;

    /** Threads for Treasury's blocking calls: a collection sweep reads one balance per online debtor. */
    private static final int TREASURY_THREADS = 2;

    /** How long a restart waits for Treasury calls already running before cutting them off. */
    private static final long TREASURY_SHUTDOWN_SECONDS = 5L;

    private @Nullable ExecutorService treasuryWorker;
    private @Nullable ShotIntentPipeline shotIntentPipelineOrNull;

    private final @NotNull AtomicReference<CaseBoardMenuConfig> caseBoardMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<VictimNotificationSettings> victimNotificationConfig = new AtomicReference<>();
    private @Nullable VictimNotificationService victimNotificationServiceOrNull;

    private @Nullable EmergencyManager emergencyManagerOrNull;

    /** The implementation, not the interface: the database wires its repository in once it is up. */
    private @Nullable InvestigationProgressManagerImp investigationProgressManagerOrNull;

    private final @NotNull AtomicReference<EmergencyTargetingSettings> emergencyTargetingConfig = new AtomicReference<>();

    private @Nullable OwnDeathTargetResolver ownDeathTargetResolverOrNull;

    private final @NotNull AtomicReference<DialogStyle> dialogStyle = new AtomicReference<>();
    private final @NotNull AtomicReference<ClaimCaseConfirmMenuSettings> claimCaseConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<AuditEntryMenuSettings> auditEntryMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<AdminSearchMenuSettings> adminSearchMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<LockedFeatureNotificationDialogSettings> lockedFeatureNotificationDialogConfig = new AtomicReference<>();

    private @Nullable FightBars fightBars;
    private final @NotNull AtomicReference<InvestigationLifecycleSettings> investigationLifecycleConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<InvestigationStepsConfig> investigationStepsConfig = new AtomicReference<>();

    private @Nullable DetectiveStepManagerImp detectiveStepManagerOrNull;

    private final @NotNull AtomicReference<ProcessingGuideSettings> processingGuideConfig = new AtomicReference<>();

    private @Nullable ProcessingGuideManagerImp processingGuideManagerOrNull;

    private final @NotNull AtomicReference<PlayerTrackingSettings> playerTrackingConfig = new AtomicReference<>();

    private @Nullable PlayerTrackingManagerImp playerTrackingManagerOrNull;


    private final @NotNull AtomicReference<EmergencyCallsMenuSettings> emergencyCallsMenuConfig = new AtomicReference<>();

    private @Nullable PoliceRegionFlagRegistry policeRegionFlagRegistryOrNull;

    private final @NotNull AtomicReference<WantedLevelHistoryMenuSettings> wantedLevelHistoryMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<WantedEntryMenuSettings> wantedEntryMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<WantedListMenuSettings> wantedListMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<WantedCreateMenuSettings> wantedCreateMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<VoidChargeConfirmMenuSettings> voidChargeConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<DeleteChargeConfirmMenuSettings> deleteChargeConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<VoidCaseConfirmMenuSettings> voidCaseConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ReplaySettingsMenuSettings> replaySettingsMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<RecordInvestigationListMenuSettings> recordInvestigationListMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<RecordInvestigationEntryMenuSettings> recordInvestigationEntryMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<MyDebtsMenuSettings> myDebtsMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PayAllConfirmMenuSettings> payAllConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<OutstandingDebtsMenuSettings> outstandingDebtsMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<DebtDetailMenuSettings> debtDetailMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PlayerFileMenuSettings> playerFileMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PlayerFileCasesMenuSettings> playerFileCasesMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PlayerDebtsMenuSettings> playerDebtsMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PlayerActionConfirmMenuSettings> playerActionConfirmMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<AdjustSentenceMenuSettings> adjustSentenceMenuConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PlayerLookupMenuSettings> playerLookupMenuConfig = new AtomicReference<>();

    private @Nullable InvestigationScannerLocations investigationScannerLocationsExtractorOrNull;

    private @Nullable InvestigationLifecycleService investigationLifecycleServiceOrNull;

    private @Nullable DetectiveNotificationService detectiveNotificationServiceOrNull;

    private final @NotNull AtomicReference<DetectiveNotificationSettings> detectiveNotificationConfig = new AtomicReference<>();

    private @Nullable JailNotificationService jailNotificationServiceOrNull;

    private final @NotNull AtomicReference<JailingSettings> jailingConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PermissionsSettings> permissionsConfig = new AtomicReference<>();

    private @Nullable PermissionService permissionServiceOrNull;

    private @Nullable PerformanceModeManager performanceModeManagerOrNull;

    private final @NotNull AtomicReference<KillLimitSettings> killLimitConfig = new AtomicReference<>();

    private @Nullable KillLimitManager killLimitManagerOrNull;

    private final @NotNull AtomicReference<ReplaySettings> replayConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ReplayActorPhysicsSettings> replayActorPhysicsConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ReplayReconstructionSettings> replayReconstructionConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<CameraPathSettings> cameraPathConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<ReplayCameraSettings> replayCameraConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<PathfindingSettings> pathfindingConfig = new AtomicReference<>();

    private @Nullable ReplayManager replayManagerOrNull;

    private @Nullable PathfindingService pathfindingServiceOrNull;

    private @Nullable SceneReachability sceneReachabilityOrNull;

    private @Nullable KillConsentManager killConsentManagerOrNull;

    private @Nullable DuelManager duelManagerOrNull;

    private @Nullable CrimeScope crimeScopeOrNull;
    private @Nullable CaseTeardown caseTeardownOrNull;

    private final @NotNull AtomicReference<DuelSettings> duelConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<JailNotificationSettings> jailNotificationConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<DiscordWebhookConfig> discordWebhookConfig = new AtomicReference<>();

    /** The one thread that talks to Discord. Built in onEnable, closed in onDisable. */
    private @Nullable HttpWebhookSender discordWebhookSender;

    private final @NotNull AtomicReference<JailMineConfig> jailMineConfig = new AtomicReference<>();

    private final @NotNull AtomicReference<InvestigationCelebrationConfig> investigationCelebrationConfig = new AtomicReference<>();

    private @Nullable ToolNotificationService toolNotificationServiceOrNull;

    private final @NotNull AtomicReference<ToolNotificationSettings> toolNotificationConfig = new AtomicReference<>();

    /** Reads the police regions early, for the flag names. Empty when it read; otherwise the line to stop the boot with. */
    private @NotNull Optional<String> readEarlyPoliceRegions() {
        String regionsFile = ConfigFolder.GAME_CONFIGS.resourcePath("police-regions-config.yml");
        try {
            ConfigManager.Peeked<PoliceRegionsSettings> regions = ConfigManager.peekNow(bundledYaml(), regionsFile, PoliceRegionsSettings.class);
            this.policeRegionsConfig.set(regions.value());
            return regions.unreadable().map(reason -> ConfigManager.unreadableLine(regionsFile, reason));
        } catch (IOException | RuntimeException unreadable) {
            StyledLog.error(getLogger(), "Boot", "Could not read police-regions-config.yml during load", unreadable);
            return Optional.of(ConfigManager.unreadableLine(regionsFile, "The file could not be opened."));
        }
    }

    @Override
    public void onLoad() {
        instanceOrNull = this;

        // WorldGuard only accepts new flags during onLoad, so the flag names are read now, before
        // the registry exists. Nothing is said about the file here: the registry reads it again with
        // everything else and reports it once. The plugin is not enabled yet, so it cannot be disabled
        // here; onEnable stops at once on a failure and nothing else is built.
        this.earlyReadFailure = readEarlyPoliceRegions().orElse(null);
        if (earlyReadFailure != null) {
            return;
        }

        // Sadly the flags cannot follow a config reload.
        this.policeRegionFlagRegistryOrNull = new PoliceRegionFlagRegistry(getLogger(), this::policeRegionsConfig);
        this.murderInvestigationFactoryOrNull = new MurderInvestigationFactoryImp(this, getLogger(), this::investigationLifecycleConfig, this::clueCollector);
        this.emergencyManagerOrNull = new EmergencyManagerImp(this, this::investigationManager);
        this.investigationProgressManagerOrNull = new InvestigationProgressManagerImp(getLogger(), this::investigationManager);
        this.detectiveNotificationServiceOrNull = new DetectiveNotificationServiceImp(
                this,
                this::offlineMessageService,
                this::detectiveNotificationConfig);
        this.jailNotificationServiceOrNull = new JailNotificationServiceImp(
                this,
                this::offlineMessageService,
                this::jailMenuConfigProvider,
                this::jailNotificationConfig);
        this.toolNotificationServiceOrNull = new ToolNotificationServiceImp(this, this::offlineMessageService, this::toolNotificationConfig);
        this.packetBrushableManagerOrNull = new PacketBrushableManagerImp();
        this.brushableRestoreJournalOrNull = new BrushableRestoreJournal(this, getLogger());
        this.packetEventsAPIOrNull = PacketEvents.getAPI();

        if(!packetEventsAPIOrNull.isLoaded()){
            packetEventsAPIOrNull.load();
        }

        registerPacketListeners(
                new BrushablePacketListener(this, this::minigameManager, packetBrushableManager()),
                new AsyncCrimeSceneListener(this, getLogger(), this::isInvestigationManagerReady, this::crimeSceneManager, this::investigationAccessHelper),
                new PacketNPCInteractListener(this, this::npcManager),
                new RegionAsyncStatusListener(this, getLogger(), this::isPoliceRegionManagerReady, this::policeRegionManager, EventPublisher.bukkit())
        );

        this.directionServiceOrNull = new DirectionServiceImp(this, getLogger());
        this.permissionServiceOrNull = new PermissionServiceImp(this, getLogger());
        this.performanceModeManagerOrNull = new PerformanceModeManager(this, getLogger(), this::homelandDatabase, this::crimeSceneManager);
        this.killConsentManagerOrNull = new KillConsentManager(getLogger(), this::homelandDatabase);
        this.duelManagerOrNull = new DuelManager(getServer(), this::duelConfig, System::currentTimeMillis, EventPublisher.bukkit(),
                new FlashingActionBar(this));
        this.crimeScopeOrNull = new CrimeScope(this::isInvestigationWorld, killConsentManager()::hasConsented,
                duelManager()::coveredByDuel, policeRegionFlagRegister()::opensMurderCases);
        this.fightManagerOrNull = new FightManagerImp();
        this.drivenItemClueManagerOrNull = new DrivenItemClueManager(getLogger(), this::bundledYaml);
        this.crimeSceneManagerOrNull = new CrimeSceneManagerImp(this);
        this.minigameManagerOrNull = new MinigameManagerImp();
        this.toolRegistryOrNull = new ToolRegistryImp(getLogger(), Bukkit::isPrimaryThread);
        this.investigationMenuConfigProviderOrNull = new InvestigationMenuConfigProvider();
        this.jailMenuConfigProviderOrNull = new JailMenuConfigProvider();
    }

    @Override
    public @NotNull CompletableFuture<Void> reloadHomelandSecurity() {
        return reloadHomelandSecurityConfigConfig()
                .thenRun(() -> getServer().getScheduler().runTask(this, () -> {
                    if (isPoliceRegionManagerReady()) {
                        policeRegionManager().loadAllWorlds();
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
            private final @NotNull AtomicInteger next = new AtomicInteger(1);

            @Override
            public @NotNull Thread newThread(@NotNull Runnable task) {
                Thread thread = new Thread(task, "HomelandSecurity-treasury-" + next.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        });

        switch (integrations.payoutBacking()) {
            case TREASURY -> {
                this.payoutService = new TreasuryPayoutServiceImp(this, getLogger(), treasuryWorker);
                StyledLog.info(getLogger(), "Boot",
                        "Treasury detected, police work will be paid out of government accounts and recorded in their ledgers.");
            }
            case VAULT -> {
                this.payoutService = new VaultPayoutServiceImp(this, getLogger());
                StyledLog.info(getLogger(), "Boot",
                        "Treasury not detected, falling back to Vault for payouts. The money moves, but no ledger entry records why.");
            }
            case NONE -> {
                this.payoutService = new UnavailablePayoutServiceImp();
                StyledLog.info(getLogger(), "Boot", "Neither Treasury nor Vault detected. Arrest and case payouts are off.");
            }
        }
        switch (integrations.fineCollectionBacking()) {
            case TREASURY -> this.fineCollectionService = new TreasuryFineCollection(this, getLogger(), treasuryWorker);
            case NONE -> {
                this.fineCollectionService = new UnavailableFineCollection();
                StyledLog.info(getLogger(), "Boot",
                        "Treasury not detected. Fines are recorded as owed, and nothing is collected until it is installed.");
            }
        }
        this.payingGovernmentOrNull = new PayingGovernment(this::regionService, this::policeRegionFlagRegister);
        this.policePayoutsOrNull = new PolicePayouts(
                this,
                getLogger(),
                this::payingGovernment,
                this::payoutService,
                this::payoutNotificationService,
                this::payoutNotificationConfig,
                this::payoutsConfig,
                EventPublisher.bukkit());
        this.payoutNotificationServiceOrNull = new PayoutNotificationServiceImp(this, this::offlineMessageService);
        this.officerNotificationServiceOrNull = new OfficerNotificationServiceImp(this, this::offlineMessageService);

        switch (integrations.economyBacking()) {
            case VAULT -> {
                this.economyService = new VaultEconomyServiceImp(this, getLogger());
                StyledLog.info(getLogger(), "Boot", "Vault detected, bail charges will go through the server economy.");
            }
            case NONE -> {
                this.economyService = new UnavailableEconomyServiceImp();
                StyledLog.warn(getLogger(), "Boot",
                        "Vault not detected. Bails cannot be charged and will be refused until Vault and an economy plugin are installed.");
            }
        }

        // PlayerNotifications first: it keeps a notification in the recipient's inbox until they
        // dismiss it and delivers over whichever medium they prefer, which includes Essentials mail
        // if the server has that module. Mailing directly is the older, lossier path - Essentials
        // stores plain strings - so it is only used when the hub is absent.
        // Registration can fail even when the API is there, so the preference is resolved first and
        // the outcome of actually registering decides whether the fallback is taken.
        Optional<OfflineMessageService> viaNotifications =
                integrations.preferredOfflineMessageBacking() == IntegrationResolver.OfflineMessageBacking.PLAYER_NOTIFICATIONS
                        ? PlayerNotificationsOfflineMessageServiceImp.register(this)
                        : Optional.empty();

        viaNotifications.ifPresentOrElse(service -> {
            this.offlineMessageService = service;
            StyledLog.info(getLogger(), "Boot", "PlayerNotifications detected, notifications for offline players go to their inbox.");
        }, () -> {
            switch (integrations.fallbackOfflineMessageBacking()) {
                case ESSENTIALS -> {
                    this.offlineMessageService = new EssentialsOfflineMessageServiceImp(this, getLogger());
                    StyledLog.info(getLogger(), "Boot", "PlayerNotifications not detected, falling back to EssentialsX mail for offline players.");
                }
                default -> {
                    this.offlineMessageService = new UnavailableOfflineMessageServiceImp();
                    StyledLog.warn(getLogger(), "Boot",
                            "Neither PlayerNotifications nor EssentialsX detected. Notifications for offline players will be dropped.");
                }
            }
        });

        switch (integrations.firearmBacking()) {
            case WEAPON_MECHANICS -> {
                registerWeaponMechanics();
                StyledLog.info(getLogger(), "Boot",
                        "WeaponMechanics detected, gun shots are recorded with the weapon, distance and direction,"
                        + " and missed shots are judged for who they were aimed at.");
            }
            case NONE -> {
                this.firearmIntegration = new UnavailableFirearmIntegrationImp();
                StyledLog.info(getLogger(), "Boot",
                        "WeaponMechanics not detected. A gun hit, if any plugin deals one, records as a melee hit with the item in hand.");
            }
        }

        Optional<NameSource> namebook = integrations.preferredNameBacking() == IntegrationResolver.NameBacking.NAMEBOOK
                ? findNamebook()
                : Optional.empty();
        namebook.ifPresentOrElse(source -> {
            this.javaNameSource = source;
            StyledLog.info(getLogger(), "Boot", "Namebook detected, player names resolve through it.");
        }, () -> {
            this.javaNameSource = new PaperProfileNameSource();
            StyledLog.info(getLogger(), "Boot", "Namebook not available. Player names resolve through the server's profile cache, then Mojang.");
        });

        if (integrations.shouldRegisterPlaceholders()) {
            registerPlaceholders();
            StyledLog.info(getLogger(), "Boot",
                    "PlaceholderAPI detected, wanted level is published as %hs_wanted_stars%, %hs_wanted_points% and %hs_wanted%.");
        } else {
            StyledLog.info(getLogger(), "Boot", "PlaceholderAPI not detected. Wanted level is not published to scoreboards or tab lists.");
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
        new WantedStarsPlaceholders(this, this::playerRecordManager, this::wantedStarsConfig).register();
    }

    /**
     * Namebook's name lookup, or empty when Namebook has not registered its service or its API does
     * not match the one this plugin was built against. A method of its own for the same reason as
     * {@link #registerPlaceholders()}: {@link NamebookNameSource} names Namebook's types, which must
     * only be resolved on a server that has them.
     */
    private @NotNull Optional<NameSource> findNamebook() {
        try {
            Optional<NameSource> namebook = NamebookNameSource.find(getServer().getServicesManager());
            if (namebook.isEmpty()) {
                StyledLog.warn(getLogger(), "Boot", "Namebook is loaded but has not registered its service.");
            }
            return namebook;
        } catch (LinkageError mismatched) {
            StyledLog.warn(getLogger(), "Boot", "Namebook is installed but its API could not be loaded (" + mismatched + ").");
            return Optional.empty();
        }
    }

    /**
     * Constructs and registers the WeaponMechanics listener. A method of its own for the same
     * reason as {@link #registerPlaceholders()}: the listener's handlers name WeaponMechanics event
     * types, and registering it makes the server resolve every one of them, which must only happen
     * on a server that has them.
     */
    private void registerWeaponMechanics() {
        this.firearmIntegration = new WeaponMechanicsFirearmIntegrationImp(this, pendingWeaponHits, shotIntentPipeline());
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
        BailConfig bail = bailConfig.get();

        if (bail == null || !bail.isOperational()) {
            StyledLog.warn(getLogger(), "Bail",
                    "Bails are switched off: set enabled to true and rate-per-minute above zero in "
                            + "game-config/bail-config.yml. Until then /hs bail answers that bails are unavailable.");
            return;
        }

        if (!economyService().isAvailable()) {
            StyledLog.warn(getLogger(), "Bail",
                    "Bails are switched on but no economy is connected to charge them, so every payment will be "
                            + "refused. Install Vault together with an economy plugin.");
            return;
        }

        StyledLog.info(getLogger(), "Bail",
                "Bails are ready: " + economyService().format(bail.ratePerMinute()) + " per minute of sentence.");
    }

    /**
     * Whether a soft-dependency API class can be loaded, without initializing it.
     *
     * @param className the fully qualified class name to probe
     * @return true when the class is on the class path
     */
    private boolean isApiAvailable(@NotNull String className) {
        try {
            Class.forName(className, false, getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    public void initNexoService(){

        if(this.getServer().getPluginManager().getPlugin("Nexo") != null){
            this.nexoServiceOrNull = new NexoServiceImp();
            StyledLog.info(getLogger(), "Boot", "Nexo plugin detected, using NexoServiceImp.");
        } else {
            this.nexoServiceOrNull = new MockNexoServiceImp();
            StyledLog.warn(getLogger(), "Boot", "Nexo plugin not detected, using MockNexoServiceImp. Nexo item support will be unavailable.");
        }
    }

    /**
     * Initializes or reloads the tool bootstrap.
     * Must be called after the InvestigationManager is ready.
     */
    @Override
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
        PlayerNames.configure(settings.display().unknownPlayerName(), settings.display().noPlayersText());
        PlayerNames.configureActors(settings.display().consoleName(), settings.display().systemName());
    }

    /**
     * Applies the console logging verbosity, when it is not the one already in force: boot applies
     * it from its early read of config.yml and again from the full load, and a wrong value should
     * be complained about once.
     */
    private void applyLoggingConfig(@NotNull PluginSettings settings) {
        PluginSettings inForce = pluginSettings.get();
        if (inForce != null && Objects.equals(inForce.logging().level(), settings.logging().level())) {
            return;
        }
        StyledLog.configure(getLogger(), settings.logging().level());
    }

    /** Prepares config.yml in the full load, before anything is stored: tells the operator once per load about a bad audit file name. */
    private @NotNull PluginSettings checkedPluginSettings(@NotNull PluginSettings settings) {
        PluginSettings.AuditSettings audit = settings.audit();
        if (!audit.reportFileIsPlain()) {
            StyledLog.entry("Boot", "audit.report-file in config.yml is not a plain file name; the audit writes "
                            + PluginSettings.AuditSettings.DEFAULT_REPORT_FILE + " instead")
                    .field("report-file", audit.reportFile())
                    .field("fix", "Write a file name with no folder in it, such as "
                            + PluginSettings.AuditSettings.DEFAULT_REPORT_FILE)
                    .warn(getLogger());
        }
        return settings;
    }

    /** Stores config.yml, and applies the log level and the display texts. Runs only once every file has read. */
    private void storePluginSettings(@NotNull PluginSettings settings) {
        applyLoggingConfig(settings);
        pluginSettings.set(settings);
        applyDisplayConfig(settings);
    }

    /**
     * Reads config.yml for the boot, before anything else can load. Three things cannot wait for the
     * full load: the log level, which decides what the rest of the boot prints, whether the database
     * is switched on, and the display texts the boot's first lines use. The full load reads the file
     * again and is what reports it, so this read says nothing. A file that cannot be read gives the
     * shipped settings, and that full load then fails and disables the plugin.
     */
    private boolean readEarlyPluginSettings() {
        ConfigManager.Peeked<PluginSettings> early;
        try {
            early = ConfigManager.peekNow(bundledYaml(), "config.yml", PluginSettings.class);
        } catch (IOException | RuntimeException unreadable) {
            StyledLog.error(getLogger(), "Boot", "Could not read config.yml", unreadable);
            early = new ConfigManager.Peeked<>(PluginSettings.SHIPPED_FALLBACK,
                    Optional.of("The file could not be opened."));
        }
        if (early.unreadable().isPresent()) {
            return stopBoot(ConfigManager.unreadableLine("config.yml", early.unreadable().orElseThrow()));
        }
        storePluginSettings(early.value());
        return true;
    }

    /** Says why the boot cannot go on and disables the plugin, before anything else is registered. Always false. */
    private boolean stopBoot(@NotNull String line) {
        StyledLog.error(getLogger(), "Boot", line + " Disabling the plugin.");
        getServer().getPluginManager().disablePlugin(this);
        return false;
    }

    /** The settings in config.yml, as last loaded. */
    public @NotNull PluginSettings pluginSettings() {
        return Objects.requireNonNullElse(pluginSettings.get(), PluginSettings.SHIPPED_FALLBACK);
    }

    private @NotNull CompletableFuture<Void> reloadHomelandSecurityConfigConfig() {
        if (configManagerOrNull == null) {
            configManagerOrNull = registerConfigs();
        }
        return configManager().reloadAll();
    }

    /**
     * Registers every plugin configuration into the {@link ConfigManager}. Runs once: the manager
     * keeps the registry and drives every load and reload from it, and the admin config command
     * reads the same registry for its completions and inspections.
     */
    private @NotNull ConfigManager registerConfigs() {
        ConfigManager configs = new ConfigManager(getLogger(), bundledYaml(),
                getServer().getScheduler().getMainThreadExecutor(this));
        configs.registerHidden(ConfigFolder.ROOT, "config.yml", PluginSettings.class,
                this::checkedPluginSettings, this::storePluginSettings, "Plugin");
        // Wording is config like any other, so a reload swaps it with the rest, or not at all.
        configs.registerHiddenFile(ConfigFolder.ROOT,
                Messages.FILE, Messages::apply, "Messages");
        // A folder read by listing it, so not one file: read and swapped in with the files.
        DrivenItemClueManager clues = drivenItemClueManager();
        configs.registerPrepared("DrivenClues", ConfigFolder.DRIVEN_CLUES.folderName(), clues::read, clues::store);
        registerGameConfigs(configs);
        registerInvestigationMenuConfigs(configs);
        registerToolConfigs(configs);
        registerMenuConfigs(configs);
        registerRecordMenuConfigs(configs);
        registerJailMenuConfigs(configs);
        registerReplayMenuConfigs(configs);
        registerEmergencyConfigs(configs);
        registerLifecycleConfigs(configs);
        registerDialogConfigs(configs);
        return configs;
    }

    /** Game Configs. */
    private void registerGameConfigs(@NotNull ConfigManager configs) {
        registerSceneAndDisplayConfigs(configs);
        registerNotificationConfigs(configs);
        registerJailEconomyAndDuelConfigs(configs);
        registerReplayConfigs(configs);
        registerJailServiceConfigs(configs);
        registerGuideAndStepConfigs(configs);
    }

    /** Clue collector, display, brushable, help, crime scene, police regions and progress. */
    private void registerSceneAndDisplayConfigs(@NotNull ConfigManager configs) {
        configs
                .registerTransform(
                        ConfigFolder.CLUE_COLLECTOR, "clue-collector.yml",
                        ClueCollectorSettings.class,
                        config -> new ClueCollector(
                                this,
                                getLogger(),
                                this::murderInvestigationFactory,
                                this::drivenItemClueManager,
                                this::profileService,
                                this::npcManager,
                                config),
                        this.clueCollector::set,
                        "ClueCollector"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "display-config.yml",
                        DisplaySettings.class,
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
                            DisplayValues.configureAttackTypes(config.attackTypeLabels(), config.attackTypeCreature());
                        },
                        "Display"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "brushable-adapter-config.yml",
                        BrushableAdapterSettings.class,
                        this.brushableAdapterConfig::set,
                        "BrushableAdapter"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "help-config.yml",
                        HelpSettings.class,
                        this.helpConfig::set,
                        "Help"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "murder-crime-scene-config.yml",
                        MurderCrimeSceneSettings.class,
                        generated -> new MurderCrimeSceneConfig(generated, getLogger()),
                        this.murderCrimeSceneConfig::set,
                        "MurderCrimeScene"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "police-regions-config.yml",
                        PoliceRegionsSettings.class,
                        this.policeRegionsConfig::set,
                        "PoliceRegions"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "investigation-progress.yml",
                        InvestigationProgressSettings.class,
                        this.investigationProgressConfig::set,
                        "InvestigationProgress"
                );
    }

    /** Detective, victim, jail, Discord and tool notifications, and the case board. */
    private void registerNotificationConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "detective-notifications-config.yml",
                        DetectiveNotificationSettings.class,
                        this.detectiveNotificationConfig::set,
                        "DetectiveNotifications"
                )
                .registerTransform(
                        ConfigFolder.INVESTIGATION_MENUS, "case-board-menu.yml",
                        CaseBoardMenuSettings.class,
                        CaseBoardMenuConfig::new,
                        this.caseBoardMenuConfig::set,
                        "CaseBoard"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "victim-notifications-config.yml",
                        VictimNotificationSettings.class,
                        this.victimNotificationConfig::set,
                        "VictimNotifications"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "jail-notifications-config.yml",
                        JailNotificationSettings.class,
                        this.jailNotificationConfig::set,
                        "JailNotifications"
                )
                .registerTransform(
                        ConfigFolder.NOTIFICATION_CONFIGS, "discord-webhooks-config.yml",
                        DiscordWebhookSettings.class,
                        settings -> new DiscordWebhookConfig(settings, getLogger()),
                        this.discordWebhookConfig::set,
                        "DiscordWebhooks"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "tool-notifications-config.yml",
                        ToolNotificationSettings.class,
                        this.toolNotificationConfig::set,
                        "ToolNotifications"
                );
    }

    /** Jailing, officer and payout notices, wanted worlds, payouts, fines, permissions, kill limit and duel. */
    private void registerJailEconomyAndDuelConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "jailing-config.yml",
                        JailingSettings.class,
                        this.jailingConfig::set,
                        "Jailing"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "officer-notifications-config.yml",
                        OfficerNotificationSettings.class,
                        this.officerNotificationConfig::set,
                        "OfficerNotifications"
                )
                .register(
                        ConfigFolder.NOTIFICATION_CONFIGS, "payout-notifications-config.yml",
                        PayoutNotificationSettings.class,
                        this.payoutNotificationConfig::set,
                        "PayoutNotifications"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "wanted-worlds-config.yml",
                        WantedWorldsSettings.class,
                        WantedWorldsConfig::new,
                        this.wantedWorldsConfig::set,
                        "WantedWorlds"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "payouts-config.yml",
                        PayoutsSettings.class,
                        this.payoutsConfig::set,
                        "Payouts"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "fines-config.yml",
                        FinesSettings.class,
                        this.finesConfig::set,
                        "Fines"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "permissions.yml",
                        PermissionsSettings.class,
                        this.permissionsConfig::set,
                        "Permissions"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "kill-limit-config.yml",
                        KillLimitSettings.class,
                        this.killLimitConfig::set,
                        "KillLimit"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "duel-config.yml",
                        DuelSettings.class,
                        this.duelConfig::set,
                        "Duel"
                );
    }

    /** Replay, camera and pathfinding. */
    private void registerReplayConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "replay-config.yml",
                        ReplaySettings.class,
                        this.replayConfig::set,
                        "Replay"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "actor-physics.yml",
                        ReplayActorPhysicsSettings.class,
                        this.replayActorPhysicsConfig::set,
                        "ReplayActorPhysics"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "reconstruction.yml",
                        ReplayReconstructionSettings.class,
                        this.replayReconstructionConfig::set,
                        "ReplayReconstruction"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "camera-path.yml",
                        CameraPathSettings.class,
                        this.cameraPathConfig::set,
                        "CameraPath"
                )
                .register(
                        ConfigFolder.REPLAY_CONFIGS, "camera-config.yml",
                        ReplayCameraSettings.class,
                        this.replayCameraConfig::set,
                        "ReplayCamera"
                )
                .register(
                        ConfigFolder.PATHFINDING_CONFIGS, "pathfinding-config.yml",
                        PathfindingSettings.class,
                        this.pathfindingConfig::set,
                        "Pathfinding"
                );
    }

    /** Jail mine, bail, surrender and wanted stars. */
    private void registerJailServiceConfigs(@NotNull ConfigManager configs) {
        configs
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "jail-mine-config.yml",
                        JailMineSettings.class,
                        generated -> new JailMineConfig(generated, getLogger()),
                        this.jailMineConfig::set,
                        "JailMine"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "bail-config.yml",
                        BailSettings.class,
                        generated -> new BailConfig(generated, getLogger()),
                        this.bailConfig::set,
                        "Bail"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "surrender-config.yml",
                        SurrenderSettings.class,
                        generated -> new SurrenderConfig(generated, getLogger()),
                        this.surrenderConfig::set,
                        "Surrender"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "wanted-stars-config.yml",
                        WantedStarsSettings.class,
                        generated -> new WantedStarsConfig(generated, getLogger()),
                        this.wantedStarsConfig::set,
                        "WantedStars"
                );
    }

    /** Processing guide, tracking, steps, celebration and the clue capture minigame. */
    private void registerGuideAndStepConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "processing-guide-config.yml",
                        ProcessingGuideSettings.class,
                        this.processingGuideConfig::set,
                        "ProcessingGuide"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "player-tracking-config.yml",
                        PlayerTrackingSettings.class,
                        this.playerTrackingConfig::set,
                        "PlayerTracking"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-steps-config.yml",
                        InvestigationStepsSettings.class,
                        InvestigationStepsConfig::new,
                        this.investigationStepsConfig::set,
                        "InvestigationSteps"
                )
                .registerTransform(
                        ConfigFolder.GAME_CONFIGS, "investigation-celebration-config.yml",
                        InvestigationCelebrationSettings.class,
                        generated -> new InvestigationCelebrationConfig(generated, getLogger()),
                        this.investigationCelebrationConfig::set,
                        "InvestigationCelebration"
                )
                .register(
                        ConfigFolder.GAME_CONFIGS, "murder-clue-capture-minigame.yml",
                        MurderClueCaptureMinigameSettings.class,
                        this.murderClueCaptureMinigameConfig::set,
                        "MurderClueCaptureMinigame"
                );
    }

    /** Investigation Menu Configs. */
    private void registerInvestigationMenuConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "weapon-attack-menu.yml",
                        WeaponAttackMenuSettings.class,
                        investigationMenuConfigProvider()::setWeaponAttackMenuConfig,
                        "WeaponAttackMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-clue-list-menu.yml",
                        InvestigationClueListMenuSettings.class,
                        investigationMenuConfigProvider()::setInvestigationClueListMenuConfig,
                        "InvestigationClueListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-item-clue-menu.yml",
                        InvestigationItemClueMenuSettings.class,
                        investigationMenuConfigProvider()::setInvestigationItemClueMenuConfig,
                        "InvestigationItemClueMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-corpse-clue-menu.yml",
                        InvestigationCorpseClueMenuSettings.class,
                        investigationMenuConfigProvider()::setInvestigationCorpseClueMenuConfig,
                        "InvestigationCorpseClueMenu"
                )
                .register(

                        ConfigFolder.INVESTIGATION_MENUS, "investigation-suspect-list-menu.yml",
                        InvestigationSuspectListMenuSettings.class,
                        investigationMenuConfigProvider()::setInvestigationSuspectListMenuConfig,
                        "InvestigationSuspectListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "suspect-detail-menu.yml",
                        SuspectDetailMenuSettings.class,
                        investigationMenuConfigProvider()::setSuspectDetailMenuConfig,
                        "SuspectDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "investigation-steps-menu.yml",
                        InvestigationStepsMenuSettings.class,
                        investigationMenuConfigProvider()::setInvestigationStepsMenuConfig,
                        "InvestigationStepsMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "step-detail-menu.yml",
                        StepDetailMenuSettings.class,
                        investigationMenuConfigProvider()::setStepDetailMenuConfig,
                        "StepDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "murder-investigation-detail-menu.yml",
                        MurderInvestigationMenuSettings.class,
                        investigationMenuConfigProvider()::setMurderInvestigationDetailMenuConfig,
                        "MurderInvestigationDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "case-admin-menu.yml",
                        CaseAdminMenuSettings.class,
                        investigationMenuConfigProvider()::setCaseAdminMenuConfig,
                        "CaseAdminMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "case-admin-clues-menu.yml",
                        CaseAdminCluesMenuSettings.class,
                        investigationMenuConfigProvider()::setCaseAdminCluesMenuConfig,
                        "CaseAdminCluesMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "set-progress-menu.yml",
                        SetProgressMenuSettings.class,
                        investigationMenuConfigProvider()::setSetProgressMenuConfig,
                        "SetProgressMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "remove-detective-confirm-menu.yml",
                        RemoveDetectiveConfirmMenuSettings.class,
                        investigationMenuConfigProvider()::setRemoveDetectiveConfirmMenuConfig,
                        "RemoveDetectiveConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "drop-case-confirm-menu.yml",
                        DropCaseConfirmMenuSettings.class,
                        investigationMenuConfigProvider()::setDropCaseConfirmMenuConfig,
                        "DropCaseConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "delete-case-confirm-menu.yml",
                        DeleteCaseConfirmMenuSettings.class,
                        investigationMenuConfigProvider()::setDeleteCaseConfirmMenuConfig,
                        "DeleteCaseConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "void-case-confirm-menu.yml",
                        VoidCaseConfirmMenuSettings.class,
                        this.voidCaseConfirmMenuConfig::set,
                        "VoidCaseConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "attack-list-menu.yml",
                        AttackListMenuSettings.class,
                        investigationMenuConfigProvider()::setAttackListMenuConfig,
                        "AttackListMenu"
                );
    }

    /** Tool Configs. */
    private void registerToolConfigs(@NotNull ConfigManager configs) {
        configs
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "handcuffs-config.yml",
                        HandCuffsSettings.class,
                        HandCuffsConfig::new,
                        this.handCuffsConfig::set,
                        "HandCuffs"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "baton-config.yml",
                        BatonToolSettings.class,
                        BatonToolConfig::new,
                        this.batonToolConfig::set,
                        "Baton"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "taser-config.yml",
                        TaserToolSettings.class,
                        TaserToolConfig::new,
                        this.taserToolConfig::set,
                        "Taser"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "magnified-glass-config.yml",
                        MagnifiedGlassSettings.class,
                        MagnifiedGlassConfig::new,
                        this.magnifiedGlassConfig::set,
                        "MagnifiedGlass"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "investigation-scanner-config.yml",
                        InvestigationScannerToolSettings.class,
                        InvestigationScannerToolConfig::new,
                        this.investigationScannerToolConfig::set,
                        "InvestigationScanner"
                )
                .register(
                        ConfigFolder.TOOL_CONFIGS, "scanner-analysis-config.yml",
                        ScannerAnalysisSettings.class,
                        this.scannerAnalysisConfig::set,
                        "ScannerAnalysis"
                )
                .registerTransform(
                        ConfigFolder.TOOL_CONFIGS, "pepperspray-config.yml",
                        PepperSprayToolSettings.class,
                        PepperSprayToolConfig::new,
                        this.pepperSprayToolConfig::set,
                        "PepperSpray"
                );
    }

    /** Menu Configs. */
    private void registerMenuConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.MENU_CONFIGS, "clue-search-init-menu.yml",
                        ClueSearchInitMenuSettings.class,
                        this.clueSearchInitMenuConfig::set,
                        "ClueSearchInitMenu"
                )
                .register(
                        ConfigFolder.MENU_CONFIGS, "investigation-scanner-main-menu.yml",
                        InvestigationScannerMainMenuSettings.class,
                        this.investigationScannerMainMenuConfig::set,
                        "InvestigationScannerMainMenu"
                );
    }

    /** Record Menu Configs. */
    private void registerRecordMenuConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.RECORD_MENUS, "police-record-menu.yml",
                        PoliceRecordMenuSettings.class,
                        this.policeRecordMenuConfig::set,
                        "PoliceRecordMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "criminal-record-menu.yml",
                        CriminalRecordMenuSettings.class,
                        this.criminalRecordMenuConfig::set,
                        "CriminalRecordMenu"
                )
                .register(ConfigFolder.RECORD_MENUS, "my-status-menu.yml",
                        MyStatusMenuSettings.class,
                        this.myStatusMenuConfig::set,
                        "MyStatusMenu")
                .register(ConfigFolder.RECORD_MENUS, "record-investigation-menu.yml",
                        RecordInvestigationListMenuSettings.class,
                        this.recordInvestigationListMenuConfig::set,
                        "RecordInvestigationMenu")
                .register(ConfigFolder.RECORD_MENUS, "record-investigation-entry-menu.yml",
                        RecordInvestigationEntryMenuSettings.class,
                        this.recordInvestigationEntryMenuConfig::set,
                        "RecordInvestigationEntryMenu")
                .register(ConfigFolder.RECORD_MENUS, "my-debts-menu.yml",
                        MyDebtsMenuSettings.class,
                        this.myDebtsMenuConfig::set,
                        "MyDebtsMenu")
                .register(ConfigFolder.RECORD_MENUS, "pay-all-confirm-menu.yml",
                        PayAllConfirmMenuSettings.class,
                        this.payAllConfirmMenuConfig::set,
                        "PayAllConfirmMenu")
                .register(ConfigFolder.RECORD_MENUS, "outstanding-debts-menu.yml",
                        OutstandingDebtsMenuSettings.class,
                        this.outstandingDebtsMenuConfig::set,
                        "OutstandingDebtsMenu")
                .register(ConfigFolder.RECORD_MENUS, "debt-detail-menu.yml",
                        DebtDetailMenuSettings.class,
                        this.debtDetailMenuConfig::set,
                        "DebtDetailMenu")
                .register(ConfigFolder.RECORD_MENUS, "player-file-menu.yml",
                        PlayerFileMenuSettings.class,
                        this.playerFileMenuConfig::set,
                        "PlayerFileMenu")
                .register(ConfigFolder.RECORD_MENUS, "player-file-cases-menu.yml",
                        PlayerFileCasesMenuSettings.class,
                        this.playerFileCasesMenuConfig::set,
                        "PlayerFileCasesMenu")
                .register(ConfigFolder.RECORD_MENUS, "player-debts-menu.yml",
                        PlayerDebtsMenuSettings.class,
                        this.playerDebtsMenuConfig::set,
                        "PlayerDebtsMenu")
                .register(ConfigFolder.RECORD_MENUS, "player-action-confirm-menu.yml",
                        PlayerActionConfirmMenuSettings.class,
                        this.playerActionConfirmMenuConfig::set,
                        "PlayerActionConfirmMenu")
                .register(ConfigFolder.RECORD_MENUS, "adjust-sentence-menu.yml",
                        AdjustSentenceMenuSettings.class,
                        this.adjustSentenceMenuConfig::set,
                        "AdjustSentenceMenu")
                .register(ConfigFolder.RECORD_MENUS, "player-lookup-menu.yml",
                        PlayerLookupMenuSettings.class,
                        this.playerLookupMenuConfig::set,
                        "PlayerLookupMenu")
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-level-history-menu.yml",
                        WantedLevelHistoryMenuSettings.class,
                        this.wantedLevelHistoryMenuConfig::set,
                        "WantedLevelHistoryMenuConfig"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-entry-menu.yml",
                        WantedEntryMenuSettings.class,
                        this.wantedEntryMenuConfig::set,
                        "WantedEntryMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-list-menu.yml",
                        WantedListMenuSettings.class,
                        this.wantedListMenuConfig::set,
                        "WantedListMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "wanted-create-menu.yml",
                        WantedCreateMenuSettings.class,
                        this.wantedCreateMenuConfig::set,
                        "WantedCreateMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "void-charge-confirm-menu.yml",
                        VoidChargeConfirmMenuSettings.class,
                        this.voidChargeConfirmMenuConfig::set,
                        "VoidChargeConfirmMenu"
                )
                .register(
                        ConfigFolder.RECORD_MENUS, "delete-charge-confirm-menu.yml",
                        DeleteChargeConfirmMenuSettings.class,
                        this.deleteChargeConfirmMenuConfig::set,
                        "DeleteChargeConfirmMenu"
                );
    }

    /** Jail Menus. */
    private void registerJailMenuConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-list-menu.yml",
                        JailListMenuSettings.class,
                        jailMenuConfigProvider()::setJailListMenuConfig,
                        "JailListMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-confirm-menu.yml",
                        JailConfirmMenuSettings.class,
                        jailMenuConfigProvider()::setJailConfirmMenuConfig,
                        "JailConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-confirm-menu.yml",
                        ProcessingRoomConfirmMenuSettings.class,
                        jailMenuConfigProvider()::setProcessingRoomConfirmMenuConfig,
                        "ProcessingRoomConfirmMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "processing-list-menu.yml",
                        ProcessingRoomListMenuSettings.class,
                        jailMenuConfigProvider()::setProcessingRoomListMenuConfig,
                        "ProcessingRoomListMenuConfig"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-sentence-menu.yml",
                        JailSentenceMenuSettings.class,
                        jailMenuConfigProvider()::setJailSentenceMenuConfig,
                        "JailSentenceMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-history-menu.yml",
                        JailHistoryMenuSettings.class,
                        jailMenuConfigProvider()::setJailHistoryMenuConfig,
                        "JailHistoryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "jail-entry-menu.yml",
                        JailEntryMenuSettings.class,
                        jailMenuConfigProvider()::setJailEntryMenuConfig,
                        "JailEntryMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "bail-menu.yml",
                        BailMenuSettings.class,
                        jailMenuConfigProvider()::setBailMenuConfig,
                        "BailMenu"
                )
                .register(
                        ConfigFolder.JAIL_MENUS, "surrender-confirm-menu.yml",
                        SurrenderConfirmMenuSettings.class,
                        jailMenuConfigProvider()::setSurrenderConfirmMenuConfig,
                        "SurrenderConfirmMenu"
                );
    }

    /** Replay Menus. */
    private void registerReplayMenuConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.REPLAY_MENUS, "replay-settings-menu.yml",
                        ReplaySettingsMenuSettings.class,
                        this.replaySettingsMenuConfig::set,
                        "ReplaySettingsMenu"
                );
    }

    /** Emergency Configs. */
    private void registerEmergencyConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "emergency-targeting-config.yml",
                        EmergencyTargetingSettings.class,
                        this.emergencyTargetingConfig::set,
                        "EmergencyTargeting"
                )

                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "emergency-calls-menu.yml",
                        EmergencyCallsMenuSettings.class,
                        this.emergencyCallsMenuConfig::set,
                        "EmergencyCallsMenu"
                );
    }

    /** Investigation Lifecycle Configs. */
    private void registerLifecycleConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.GAME_CONFIGS, "investigation-lifecycle.yml",
                        InvestigationLifecycleSettings.class,
                        this.investigationLifecycleConfig::set,
                        "InvestigationLifecycle"
                );
    }

    /** Dialog Configs. */
    private void registerDialogConfigs(@NotNull ConfigManager configs) {
        configs
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "claim-case-confirm-menu.yml",
                        ClaimCaseConfirmMenuSettings.class,
                        this.claimCaseConfirmMenuConfig::set,
                        "ClaimCaseConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "audit-entry-menu.yml",
                        AuditEntryMenuSettings.class,
                        this.auditEntryMenuConfig::set,
                        "AuditEntryMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "admin-search-menu.yml",
                        AdminSearchMenuSettings.class,
                        this.adminSearchMenuConfig::set,
                        "AdminSearchMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "voided-list-menu.yml",
                        VoidedListMenuSettings.class,
                        this.voidedListMenuConfig::set,
                        "VoidedListMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "void-headings.yml",
                        VoidHeadingSettings.class,
                        this.voidHeadingConfig::set,
                        "VoidHeadings"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "void-detail-menu.yml",
                        VoidDetailMenuSettings.class,
                        this.voidDetailMenuConfig::set,
                        "VoidDetailMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "reinstate-void-confirm-menu.yml",
                        ReinstateVoidConfirmMenuSettings.class,
                        this.reinstateVoidConfirmMenuConfig::set,
                        "ReinstateVoidConfirmMenu"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "delete-voided-case-confirm-menu.yml",
                        DeleteVoidedCaseConfirmMenuSettings.class,
                        this.deleteVoidedCaseConfirmMenuConfig::set,
                        "DeleteVoidedCaseConfirmMenu"
                )
                .register(ConfigFolder.MENU_CONFIGS, "home-menu.yml",
                        HomeMenuSettings.class,
                        this.homeMenuConfig::set,
                        "HomeMenu")
                .register(ConfigFolder.MENU_CONFIGS, "duel-challenge-menu.yml",
                        DuelChallengeMenuSettings.class,
                        this.duelChallengeMenuConfig::set,
                        "DuelChallengeMenu")
                .register(ConfigFolder.MENU_CONFIGS, "incoming-duel-menu.yml",
                        IncomingDuelMenuSettings.class,
                        this.incomingDuelMenuConfig::set,
                        "IncomingDuelMenu")
                .register(ConfigFolder.MENU_CONFIGS, "settings-menu.yml",
                        SettingsMenuSettings.class,
                        this.settingsMenuConfig::set,
                        "SettingsMenu")
                .register(ConfigFolder.MENU_CONFIGS, "admin-tools-menu.yml",
                        AdminToolsMenuSettings.class,
                        this.adminToolsMenuConfig::set,
                        "AdminToolsMenu")
                .register(ConfigFolder.MENU_CONFIGS, "scanner-list-menu.yml",
                        ScannerListMenuSettings.class,
                        this.scannerListMenuConfig::set,
                        "ScannerListMenu")
                .register(ConfigFolder.MENU_CONFIGS, "remove-scanner-confirm-menu.yml",
                        RemoveScannerConfirmMenuSettings.class,
                        this.removeScannerConfirmMenuConfig::set,
                        "RemoveScannerConfirmMenu")
                .register(ConfigFolder.MENU_CONFIGS, "minigame-list-menu.yml",
                        MinigameListMenuSettings.class,
                        this.minigameListMenuConfig::set,
                        "MinigameListMenu")
                .register(ConfigFolder.MENU_CONFIGS, "shots-menu.yml",
                        ShotsMenuSettings.class,
                        this.shotsMenuConfig::set,
                        "ShotsMenu")
                .registerTransform(
                        ConfigFolder.MENU_CONFIGS, "dialog-style.yml",
                        DialogStyleSettings.class,
                        settings -> new DialogStyle(settings, getLogger()),
                        this.dialogStyle::set,
                        "DialogStyle"
                )
                .register(
                        ConfigFolder.INVESTIGATION_MENUS, "locked-feature-notification-dialog.yml",
                        LockedFeatureNotificationDialogSettings.class,
                        this.lockedFeatureNotificationDialogConfig::set,
                        "LockedFeatureNotificationDialog"
                );
    }


    /**
     * Builds every command's Brigadier tree and registers the trees with Paper, through
     * {@link LifecycleEvents#COMMANDS}.
     * <p>
     * Each command family adds its branch and its help line to one {@link CommandRegistration}, in
     * {@link HomelandSecurityCommands#registerAll}, so the tree is the single source of parsing and
     * completion.
     */
    private void registerCommands() {
        CommandRegistration commands = new CommandRegistration();
        HomelandSecurityCommands.registerAll(commands, this, new CaseAuditor(
                this,
                getLogger(),
                this::investigationLifecycleConfig,
                this::investigationManager,
                this::pluginSettings,
                this::homelandDatabase,
                this::findRecordVoider,
                this::playerRecordManager));

        // Paper asks for the commands when the server is ready for them, and again on a reload of
        // its command tree. The trees are built once; each is the same every time it is asked for.
        List<CommandRegistration.Root> roots = commands.build();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> roots.forEach(
                root -> event.registrar().register(root.node(), root.description(), root.aliases())));
    }

    @Override
    public void onEnable() {
        if (!readEarlyFiles()) {
            return;
        }

        buildEarlyServices();

        initIntegrations();

        // Posts to Discord leave the main thread here and never come back to it.
        discordWebhookSender = new HttpWebhookSender(getLogger());

        registerCommands();

        if (!pluginSettings().mysql().enabled()) {
            StyledLog.error(getLogger(), "Boot",
                    "mysql.enabled is false in config.yml. HomelandSecurity requires its database and cannot run without it; disabling the plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        buildProfileService();
        StyledLog.info(getLogger(), "Boot", "HomelandSecurity plugin enabled!");

        registerEarlyListeners(startFightRecording());

        lateInit();

        getServer().getScheduler().runTask(this, () -> packetEventsAPI().init());
    }

    /**
     * The three files the boot reads before its full load: {@code config.yml}, {@code messages.yml},
     * and what {@code onLoad} read. False when one is unreadable, and the plugin has been stopped.
     */
    private boolean readEarlyFiles() {
        if (earlyReadFailure != null) {
            stopBoot(earlyReadFailure);
            return false;
        }
        if (!readEarlyPluginSettings()) {
            return false;
        }
        Optional<String> unreadableMessages = Messages.loadEarly(getLogger(), this::bundledYaml);
        if (unreadableMessages.isPresent()) {
            stopBoot(ConfigManager.unreadableLine(Messages.FILE, unreadableMessages.orElseThrow()));
            return false;
        }
        return true;
    }

    /** What the rest of the boot is built on that needs no config: the scanner locations, the teardown, Nexo, the missed-shot worker. */
    private void buildEarlyServices() {
        this.investigationScannerLocationsExtractorOrNull = new InvestigationScannerLocations(
                this::homelandDatabase, getLogger());
        this.caseTeardownOrNull = new CaseTeardown(minigameManager(), crimeSceneManager(), emergencyManager(),
                investigationProgressManager(), this::homelandDatabase, getLogger());

        initNexoService();

        // One thread, so shots from one shooter are judged in the order they were fired and the
        // worker's cooldown state needs no locking. Shut down in onDisable.
        shotIntentWorker = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "HomelandSecurity-shot-intent");
            thread.setDaemon(true);
            return thread;
        });
        shotIntentPipelineOrNull = new ShotIntentPipeline(
                () -> ShotIntentRules.from(this::investigationLifecycleConfig), shotIntentWorker);
    }

    private void buildProfileService() {
        // Every name and skin lookup in the plugin goes through this one seam: the profile service
        // resolves Java accounts through Namebook or Paper and Bedrock (Floodgate) accounts through
        // the Geyser Global API.
        boolean floodgateAvailable = isApiAvailable("org.geysermc.floodgate.api.FloodgateApi")
                && getServer().getPluginManager().getPlugin("floodgate") != null;
        profileServiceOrNull = new ProfileServiceImp(Objects.requireNonNull(javaNameSource, "The name source is not initialized yet."), floodgateAvailable);
        if (floodgateAvailable) {
            StyledLog.info(getLogger(), "Boot", "Floodgate detected, Bedrock profiles resolve through its API.");
        }
    }

    /** The listeners {@link #startFightRecording} builds, handed to the early batch. */
    private record FightListeners(@NotNull ProjectileShotListener projectiles, @NotNull DamageRecordListener damage,
                                  @NotNull HazardBlameListener hazards, @NotNull BlockKillListener blocks,
                                  @NotNull LastingHarmListener lastingHarm) {
    }

    /** The recorder and what feeds it: missed shots, hazards, lasting harm, and the duel's clock. */
    private @NotNull FightListeners startFightRecording() {
        // The vanilla projectiles in flight: told of by their listener, read by the recorder and the
        // tick task that judges misses.
        ProjectileShots projectileShots = new ProjectileShots(shotIntentPipeline(), Bukkit::isPrimaryThread);
        ProjectileShotListener projectileShotListener = new ProjectileShotListener(projectileShots, Bukkit::getCurrentTick);

        // Which life each player is in: what each hit, and each notice a bystander is told, keeps.
        PlayerLives playerLives = new PlayerLives();

        // Told of every first blow between two players, by both recording paths: a hit and a miss.
        FightStartNotifications fightStartNotifications =
                new FightStartNotifications(getServer(), this::investigationLifecycleConfig, playerLives);

        // The main thread's whole share of judging missed shots: one task a tick that records what
        // the worker found, walks the arrows in flight and snapshots where everyone stands.
        // Asked as each hit is recorded: a hit that would be no crime there and then is nobody's to
        // answer for, and a duel or a region is known only at that moment.
        LawfulHits lawfulHits = (victim, answeringVictim, answeringAttacker, where) ->
                crimeScope().judge(victim, answeringVictim, answeringAttacker, where);

        ShotIntentTicker missedShots = new ShotIntentTicker(
                fightManager(), fightStartNotifications, shotIntentPipeline(), projectileShots, getServer(),
                this::investigationLifecycleConfig, this::isMissRecordableWorld, Bukkit::getCurrentTick,
                lawfulHits, playerLives, getLogger());
        getServer().getScheduler().runTaskTimer(this, missedShots, 1L, 1L);
        // A near miss waiting to be recorded goes in ahead of the blow that answers it.
        JudgedHits judgedHits = (attacker, struck, lawful) -> {
            missedShots.beforeHit(attacker, struck);
            duelManager().judged(attacker, struck, lawful);
        };

        // The recorder is told of every hit by its listener and tells the hazard rule; the listener
        // beside it sees the pulls and blasts that are not damage, and once a tick looks at whoever
        // is in the air.
        SetOffBlasts setOffBlasts = new SetOffBlasts(Bukkit::getCurrentTick, SetOffBlasts::damageTypeOf);
        fightRecorderOrNull = new FightRecorder(
                fightManager(), fightStartNotifications, projectileShots, pendingWeaponHits, Bukkit::getCurrentTick,
                hazardBlame, Hazards::of, this::investigationLifecycleConfig, lawfulHits, judgedHits,
                lastingHarm, Hazards::lasting,
                setOffBlasts::blastOf, playerLives);
        DamageRecordListener damageRecordListener = new DamageRecordListener(getServer(), fightRecorder());
        BlockKillListener blockKillListener = new BlockKillListener(setOffBlasts, new DroppedBlocks(Bukkit::getCurrentTick));

        // Learns who set somebody alight, withered or poisoned them, as it happens: the damage that
        // follows names nobody, and the recorder asks whose it is.
        LastingHarmListener lastingHarmListener = new LastingHarmListener(
                lastingHarm, lawfulHits, Bukkit::getCurrentTick,
                LastingHarmListener::causeOf, LastingHarmListener::kindOf);
        HazardBlameListener hazardBlameListener = new HazardBlameListener(
                getServer(), hazardBlame, fightRecorder(), this::investigationLifecycleConfig, Bukkit::getCurrentTick,
                ItemBytes.of(new ItemStack(Material.WIND_CHARGE)));
        getServer().getScheduler().runTaskTimer(this, hazardBlameListener::tick, 1L, 1L);

        // Warns duellists before their duel runs out, then ends it: after that a kill is a crime again.
        getServer().getScheduler().runTaskTimer(this, duelManager()::tick, 20L, 20L);

        // Pulled from what the fights and the duels say, so no end can be missed: a fight ends by the clock.
        FightBars bars = new FightBars(getServer(), this::fightManager, fightLimits(), this::duelManager,
                this::investigationLifecycleConfig, this::duelConfig, new FlashingActionBar(this), System::currentTimeMillis,
                playerLives);
        this.fightBars = bars;
        getServer().getScheduler().runTaskTimer(this, bars::tick, 20L, 20L);

        // Only touches its own map while handling events, so it belongs in the early batch: a death
        // it misses is a death its victim cannot report.
        ownDeathTargetResolverOrNull = new OwnDeathTargetResolver(this::investigationManager, this::emergencyTargetingConfig);

        return new FightListeners(projectileShotListener, damageRecordListener, hazardBlameListener, blockKillListener, lastingHarmListener);
    }

    /** The listeners that read nothing built late, registered at once. */
    private void registerEarlyListeners(@NotNull FightListeners fight) {
        // Listeners that consult throwing plugin getters (regions, jail, brush awards) register in
        // the late batch instead, once the components they need exist.
        registerListeners(
                fight.projectiles(),
                fight.damage(),
                fight.hazards(),
                fight.blocks(),
                fight.lastingHarm(),
                new NPCInteractionListener(this::npcManager, this::investigationManager),
                new CorpseInteractListener(this),
                new OwnDeathListener(ownDeathTargetResolver()),
                new MinigameClueListener(getLogger(), this::minigameManager),
                new DetectiveStepChangeListener(this::detectiveNotificationService),
                new SolvedCasePayoutListener(this::policePayouts),
                new WantedWorldBlacklistListener(this, getLogger(), this::playerRecordManager, this::wantedWorldsConfig),
                new WantedAlertListener(
                        this,
                        getLogger(),
                        this::playerRecordManager,
                        this::officerNotificationService,
                        this::officerNotificationConfig,
                        EventPublisher.bukkit(),
                        Visibility.of(getServer())),
                new NewCaseBroadcastListener(this::detectiveNotificationService, this::detectiveNotificationConfig),
                new CelebrationFireworkListener(),
                new BrushableProtectionBypassListener(this::packetBrushableManager, this::minigameManager),
                new BrushableChunkLoadListener(this),
                new BrushableIntegrityListener(this::packetBrushableManager, this::minigameManager),
                new BrushCompletionListener(this, this::minigameManager, this::packetBrushableManager, EventPublisher.bukkit()),
                new NPCDisplayListener(this::npcManager, this::performanceModeManager, this::isReplayManagerReady, this::replayManager),
                new StaleNPCCleanupListener(),
                new MenuTrailCleanupListener(),
                new DirectionListener(Objects.requireNonNull(directionServiceOrNull, "DirectionService is not initialized yet."))
        );
    }

    private void lateInit() {
        new BukkitRunnable() {

            @Override
            public void run() {
                runBootChain();
            }
        }.runTaskLater(this, 5L);
    }

    /**
     * The boot after {@code onEnable}, five ticks in, on the main thread. Up to the scanners, each
     * stage starts when the one before it has finished: the configs, then the regions and the
     * database, then what the database holds, the crime scenes, the progress sessions and the
     * scanners. After that the tools, the late listeners and the api are each a task queued for the
     * main thread, in that order, so they run in that order; the inactivity drop is armed as they
     * are queued. A queued step that fails is logged, and the api is then not registered
     * ({@link #lateBootStep}).
     */
    private void runBootChain() {
        // Before anything else, and strictly before crime scenes activate: scene
        // constructors snapshot the current world as the original block data, so any
        // suspicious sand a crash left behind must be swept back to its original first.
        brushableRestoreJournal().sweepOnBoot();

        regionServiceOrNull = new RegionServiceImp();

        // reload configs -> startDatabase (which loads investigations) -> extract scanner locations -> reload tools
        // -> register DeathInvestigationListener
        StyledLog.debug(getLogger(), "Boot", "Starting initialization chain...");

        // load all configs so they're ready when investigations are loaded
        reloadHomelandSecurity()
                .thenCompose(_ -> {
                    StyledLog.debug(getLogger(), "Boot", "Configs loaded, starting database...");
                    buildRegionsAndCaseAccess();
                    return startDatabase();
                })
                .thenCompose(_ -> {
                    StyledLog.debug(getLogger(), "Boot", "Database ready, activating crime scenes for open investigations...");
                    buildWhatTheDatabaseHolds();
                    CompletableFuture<Void> scenesActivated = new CompletableFuture<>();

                    activateCrimeScenes(scenesActivated);

                    return scenesActivated;
                })
                .thenCompose(_ -> {
                    StyledLog.debug(getLogger(), "Boot", "Restoring detective progress sessions...");
                    return restoreProgressSessions();
                })
                .thenCompose(_ -> {
                    StyledLog.debug(getLogger(), "Boot", "Loading scanner locations...");
                    return investigationScannerLocations().loadAsync();
                })
                .thenAccept(_ -> StyledLog.debug(getLogger(), "Boot", "Scanner locations loaded: "
                        + investigationScannerLocations().storedCount() + " locations found."))
                .thenRun(() -> getServer().getScheduler().runTask(this, () -> lateBootStep("initialize the tools", () -> {
                    StyledLog.debug(getLogger(), "Boot", "Initializing tools...");
                    reloadTools();
                    StyledLog.debug(getLogger(), "Boot", "Tools initialized.");
                })))
                .thenRun(() -> registerListeners())
                .thenRun(() -> armInactivityEvaluator())
                // Last, and only when every stage before it finished: a failed boot hands
                // no other plugin a service whose managers are missing.
                .thenRun(() -> getServer().getScheduler().runTask(this, () -> registerApi()))
                .exceptionally(throwable -> {
                    bootFailed(throwable);
                    return null;
                });
    }

    /** The regions' manager, with the worlds loaded on the next tick, and the rule for who may reach a case. */
    private void buildRegionsAndCaseAccess() {
        policeRegionManagerOrNull = new PoliceRegionManagerImp(
                regionService(),
                this::policeRegionsConfig,
                getLogger(),
                this::policeRegionFlagRegister);

        this.getServer().getScheduler().runTask(this, () ->{
            policeRegionManager().loadAllWorlds();
        });

        investigationAccessHelperOrNull = new InvestigationAccessHelper(
                this,
                this::investigationProgressConfig,
                this::crimeSceneManager,
                this::investigationProgressManager,
                this::detectiveNotificationService);
    }

    /**
     * Everything built from what the database holds, in the order each needs the one before: the
     * jail, the fines, voiding, the kill limit, bail and surrender, a case's lifecycle and steps, the
     * guides, and replays.
     */
    private void buildWhatTheDatabaseHolds() {
        buildJailingManager();
        buildFineDebts();
        buildRecordVoiding();
        buildKillLimitBailAndSurrender();
        buildCaseLifecycleAndSteps();
        buildGuides();
        buildReplays();
    }

    private void buildJailingManager() {
        JailingManagerImp createdJailing = new JailingManagerImp(
                regionService(),
                homelandDatabase(),
                this,
                getLogger(),
                this::playerRecordManager,
                this::permissionsConfig,
                this::permissionService,
                this::jailingConfig,
                this::jailNotificationService,
                this::policePayouts,
                this::fineDebts,
                this::payingGovernment,
                this::toolRegistry,
                this::policeRegionManager,
                this::policeRegionFlagRegister,
                EventPublisher.bukkit());
        jailingManagerOrNull = createdJailing;
        createdJailing.loadHistory().thenRun(() -> jailHistoryLoaded.complete(createdJailing));
        // The sweep behind the crossings: an escape whose crossing was lost (its handler threw, or the
        // server never agreed with it) is still marked here. Each scan is safe to repeat.
        getServer().getScheduler().runTaskTimer(this, () -> createdJailing.fugitiveManager().scanFugitives(),
                FUGITIVE_SWEEP_TICKS, FUGITIVE_SWEEP_TICKS);
    }

    private void buildFineDebts() {
        // Beside the jailing manager: a jailing levies the fines, so the debts
        // must be held before the first one can happen.
        fineDebtsOrNull = new FineDebts(
                new FineDebtModule(homelandDatabase()),
                fineCollectionService,
                payoutService,
                new ChatFineNotices(getServer(), this::payoutNotificationService, payoutService),
                EventPublisher.bukkit(),
                this::finesConfig,
                player -> getServer().getPlayer(player) != null,
                // Dropped once disabled: a result arriving during shutdown is
                // left for the next boot, which resends a pending amount as is.
                task -> {
                    if (isEnabled()) {
                        getServer().getScheduler().runTask(this, task);
                    }
                },
                System::currentTimeMillis,
                getLogger());
        fineDebts().load();

        // Points an officer filed by hand once stored their victim as a name.
        // Each distinct name is looked up and given its account, once.
        // Each lookup is bounded: one name the name service never answers
        // for must not hold up the names after it.
        new VictimNoteConversion(homelandDatabase(),
                name -> homelandDatabase().within(accountLookups().uuidOrFailure(name),
                        VictimNoteConversion.LOOKUP_LIMIT),
                converted -> {
                    if (isEnabled() && playerRecordManagerOrNull instanceof PlayerRecordManagerImp loaded) {
                        getServer().getScheduler().runTask(this,
                                () -> loaded.victimNamed(converted));
                    }
                },
                getLogger()).run();
        getServer().getScheduler().runTaskTimer(this, fineDebts()::tick, 20L, 20L);
    }

    private void buildRecordVoiding() {
        // After the jailing manager and the debts: the eraser needs both, and a
        // void runs the eraser.
        if (playerRecordManagerOrNull instanceof PlayerRecordManagerImp records
                && jailingManagerOrNull instanceof JailingManagerImp jailing) {
            caseRecordEraser = new CaseRecordEraser(
                    this, this.getLogger(),
                    records,
                    jailing,
                    () -> jailMenuConfigProvider().jailConfirmMenuConfig(),
                    this::permissionsConfig,
                    permissionService(),
                    this::fineDebts);
        }
        if (recordVoidStore != null && caseRecordEraser != null && investigationManagerOrNull != null) {
            recordVoider = new RecordVoider(
                    recordVoidStore,
                    Objects.requireNonNull(recordVoids, "RecordVoids is not initialized yet."),
                    investigationManager(),
                    murderInvestigationPersistence(),
                    playerRecordManager(),
                    caseTeardown(),
                    caseRecordEraser,
                    EventPublisher.bukkit(),
                    getServer().getScheduler().getMainThreadExecutor(this),
                    System::currentTimeMillis,
                    getLogger());
        }
    }

    private void buildKillLimitBailAndSurrender() {
        // Same persistence model as sentences: rows plus elapsed time
        // reconstruct the exact counters, so it loads beside them.
        killLimitManagerOrNull = new KillLimitManager(
                this,
                getLogger(),
                this::homelandDatabase,
                this::killLimitConfig,
                EventPublisher.bukkit());
        killLimitManager().load();

        // Prices sentences off the jailing manager, so it is built right after it.
        bailServiceOrNull = new BailServiceImp(
                this,
                getLogger(),
                this::jailingManager,
                this::jailNotificationService,
                this::economyService,
                this::bailConfig,
                EventPublisher.bukkit());
        logBailReadiness();

        // Same reason: a surrender is priced from the jailing manager's rates
        // and books through its jailPlayer.
        surrenderServiceOrNull = new SurrenderService(this::jailingManager, this::jailMenuConfigProvider,
                this::officerNotificationConfig, this::officerNotificationService,
                this::surrenderConfig, this::policeRegionManager, EventPublisher.bukkit());

        jailProcessingManagerOrNull = new JailProcessingManagerImp();
    }

    private void buildCaseLifecycleAndSteps() {
        investigationLifecycleServiceOrNull = new InvestigationLifecycleService(
                this,
                getLogger(),
                this::emergencyManager,
                this::detectiveStepManager,
                this::crimeSceneManager,
                this::investigationAccessHelper,
                this::minigameManager,
                this::detectiveNotificationService,
                this::investigationProgressManager);

        // Steps need the investigation manager and the progress ledger, both
        // live by this point of the chain. The murder provider is the first of
        // its kind; future investigation types register alongside it.
        DetectiveStepManagerImp steps = new DetectiveStepManagerImp(this, this::investigationManager,
                this::minigameManager, this::processingGuideManager,
                this::playerTrackingManager, this::directionService,
                this::isInvestigationManagerReady, this::investigationProgressManager,
                this::investigationStepsConfig);
        detectiveStepManagerOrNull = steps;
        steps.registerProvider(new MurderInvestigationStepProvider(
                this::investigationProgressManager,
                this::investigationScannerLocations,
                this::investigationAccessHelper,
                this::investigationStepsConfig));
        steps.start();
    }

    private void buildGuides() {
        ProcessingGuideManagerImp guide = new ProcessingGuideManagerImp(this, this::playerTrackingConfig,
                this::processingGuideConfig, this::directionService);
        processingGuideManagerOrNull = guide;
        guide.start();

        PlayerTrackingManagerImp tracking = new PlayerTrackingManagerImp(this, this::playerTrackingConfig,
                this::processingGuideConfig, this::directionService, Visibility.of(getServer()));
        playerTrackingManagerOrNull = tracking;
        tracking.start();
    }

    private void buildReplays() {
        // Replays need the investigations and the database, both live here.
        // The manager takes the murder factory by its interface, so a future
        // investigation type is one more factory beside it, not a rewrite.
        pathfindingServiceOrNull = new PatheticPathfindingServiceImp(this, this::pathfindingConfig);

        // Built beside the pathfinder because it walks the same world: the clue
        // search asks it, before the detective may search, whether every clue it
        // just buried can actually be walked to.
        sceneReachabilityOrNull = new SceneReachabilityImp(this, this::pathfindingConfig);

        replayManagerOrNull = new ReplayManagerImp(
                this,
                getLogger(),
                this::profileService,
                this::packetEventsAPI,
                this::replayActorPhysicsConfig,
                this::pathfindingService,
                this::replayReconstructionConfig,
                this::cameraPathConfig,
                this::replayCameraConfig,
                this::crimeSceneManager,
                this::replayConfig,
                new ReplaySessionsModule(homelandDatabase()),
                new MurderReplayTimelineFactory(
                        this::replayConfig,
                        this::replayReconstructionConfig,
                        pathfindingService()));
    }

    /** A stage of the boot chain failed: stop for unreadable configs, otherwise start what still can. */
    private void bootFailed(@NotNull Throwable throwable) {
        // Once the jail is built, its history load ends the wait, whichever later stage failed.
        if (jailingManagerOrNull == null) {
            jailHistoryLoaded.completeExceptionally(throwable);
        }
        if (Failures.unwrap(throwable) instanceof ConfigManager.ConfigLoadException) {
            // No settings is not a state to run a jail in. A half-started plugin
            // is worse than a stopped one.
            StyledLog.error(getLogger(), "Boot", "Could not load the config files; disabling. "
                    + "Each file's failure is logged above.");
            // A server already stopping the plugin refuses a new task, and has nothing left to disable.
            if (isEnabled()) {
                getServer().getScheduler().runTask(this,
                        () -> getServer().getPluginManager().disablePlugin(this));
            }
            return;
        }
        StyledLog.error(getLogger(), "Boot", "Failed during initialization", throwable);
        if (!isEnabled()) {
            return;
        }
        // Still try to register the listener even if something failed
        getServer().getScheduler().runTask(this, () -> startDespiteErrors());
    }

    /** What the boot can still start after a failed stage: the tools, and the death listener if the late batch never ran. */
    private void startDespiteErrors() {
        StyledLog.warn(getLogger(), "Boot", "Attempting to initialize despite errors...");
        try {
            // Try to initialize tools if InvestigationManager is ready
            if (isInvestigationManagerReady()) {
                try {
                    reloadTools();
                    StyledLog.info(getLogger(), "Boot", "Tools initialized (with errors during init).");
                } catch (Exception e) {
                    StyledLog.error(getLogger(), "Boot", "Could not initialize tools", e);
                }
            }
            // Only when the main batch never ran: a failure after it would
            // otherwise register a second DeathInvestigationListener and
            // create two investigations per death.
            if (!lateListenersRegistered) {
                registerListeners(new DeathInvestigationListener(
                        this,
                        getLogger(),
                        this::fightManager,
                        this::investigationLifecycleConfig,
                        this::clueCollector,
                        this::fightRecorder,
                        this::fightOverNotices,
                        this::crimeScope,
                        this::duelManager,
                        this::crimeSceneManager,
                        this::investigationManager,
                        this::ownDeathTargetResolver,
                        this::emergencyTargetingConfig));
                StyledLog.info(getLogger(), "Boot", "DeathInvestigationListener registered (with errors during init).");
            }
        } catch (Exception e) {
            StyledLog.error(getLogger(), "Boot", "Could not register DeathInvestigationListener", e);
        }
    }

    private @Nullable FightOverNotices fightOverNoticesOrNull;

    /** The two lines a death tells, built once on first use so the listener and the death share one. */
    private @NotNull FightOverNotices fightOverNotices() {
        FightOverNotices notices = fightOverNoticesOrNull;
        if (notices == null) {
            notices = new FightOverNotices(getServer());
            fightOverNoticesOrNull = notices;
        }
        return notices;
    }

    private void registerListeners() {
        getServer().getScheduler().runTask(HomelandSecurity.this,
                () -> lateBootStep("register the late listeners", this::registerLateListenersNow));
    }

    /** The listeners registered once the boot has loaded what they need. Main thread. */
    private void registerLateListenersNow() {
        StyledLog.debug(getLogger(), "Boot", "Initialization complete, registering listeners...");
        // The sender is built at startup, before any of this runs.
        @SuppressWarnings("NullAway")
        DiscordWebhookListener discordListener = new DiscordWebhookListener(HomelandSecurity.this::discordWebhookConfig, discordWebhookSender);
        registerListeners(
                new DeathInvestigationListener(
                        this,
                        getLogger(),
                        this::fightManager,
                        this::investigationLifecycleConfig,
                        this::clueCollector,
                        this::fightRecorder,
                        this::fightOverNotices,
                        this::crimeScope,
                        this::duelManager,
                        this::crimeSceneManager,
                        this::investigationManager,
                        this::ownDeathTargetResolver,
                        this::emergencyTargetingConfig),
                new FightOverListener(fightOverNotices()),
                new InvestigationStatusListener(getLogger(), this::crimeSceneManager),
                new ClueItemLossListener(new LostClueItems(this::investigationManager,
                        new ClueTakeBacks(this::investigationProgressManager,
                                this::investigationAccessHelper, this::minigameManager))),
                new InvestigationSolvedWantedListener(this, getLogger(), this::investigationLifecycleConfig, this::playerRecordManager),
                new WantedGroupListener(HomelandSecurity.this::permissionsConfig, HomelandSecurity.this::permissionService),
                new KillLimitListener(HomelandSecurity.this, HomelandSecurity.this::crimeScope, HomelandSecurity.this::killLimitManager),
                new MinigameQuitListener(HomelandSecurity.this::minigameManager),
                new PerformanceModeListener(performanceModeManager()),
                new KillConsentListener(killConsentManager()),
                new DuelListener(duelManager()),
                new InvestigationSolvedVictimListener(HomelandSecurity.this::victimNotificationService),
                new ToolActivationListener(HomelandSecurity.this::toolRegistry, Bukkit::getCurrentTick),
                new InvestigationScannerLocationListener(HomelandSecurity.this),
                new JailSentenceListener(
                        this,
                        getLogger(),
                        this::jailingManager,
                        this::jailNotificationService,
                        this::policeRegionManager),
                new DebtCollectionListener(HomelandSecurity.this::fineDebts),
                new RestraintEscapeListener(HomelandSecurity.this::jailProcessingManager, HomelandSecurity.this::jailNotificationService,
                        HomelandSecurity.this::jailingConfig),
                new HandcuffEscapeListener(HomelandSecurity.this::toolRegistry),
                new CuffedAttackListener(HomelandSecurity.this::handCuffsConfig),
                new ReplayEscapeListener(HomelandSecurity.this::isReplayManagerReady, HomelandSecurity.this::replayManager),
                new ReplayQuitListener(HomelandSecurity.this::isReplayManagerReady, HomelandSecurity.this::replayManager),
                new ReplayJoinListener(HomelandSecurity.this::isReplayManagerReady, HomelandSecurity.this::replayManager),
                new ReplayChunkListener(HomelandSecurity.this::isReplayManagerReady, HomelandSecurity.this::replayManager),
                new ReplayCameraSeatListener(HomelandSecurity.this::isReplayManagerReady, HomelandSecurity.this::replayManager),
                new DetectiveStepListener(Objects.requireNonNull(detectiveStepManagerOrNull, "DetectiveStepManager is not initialized yet.")),
                new JailEscapeListener(
                        this,
                        getLogger(),
                        this::jailingManager,
                        this::jailNotificationService,
                        this::policeRegionManager,
                        this::regionService,
                        this::jailingConfig),
                new FugitiveListener(this, getLogger(), this::jailingManager),
                new JailMineListener(this, getLogger(), this::jailingManager, this::jailNotificationService, this::jailMineConfig),
                new JailPropertyListener(HomelandSecurity.this, HomelandSecurity.this::regionService, HomelandSecurity.this::policeRegionManager,
                        HomelandSecurity.this::jailingManager, HomelandSecurity.this::jailNotificationService, HomelandSecurity.this::jailingConfig),
                new ClueBrushListener(HomelandSecurity.this::investigationAccessHelper, HomelandSecurity.this::investigationManager),
                new RegionListener(HomelandSecurity.this::policeRegionManager, HomelandSecurity.this::jailingManager,
                HomelandSecurity.this::jailMineConfig),
                new ProcessingRoomListener(HomelandSecurity.this, EventPublisher.bukkit()),
                discordListener
        );
        lateListenersRegistered = true;

        // Prisoners who joined between the sentence restore and this registration missed both
        // resume paths (the join listener did not exist yet); sweep them once now.
        if (jailingManagerOrNull instanceof JailingManagerImp jailingManagerImp) {
            jailingManagerImp.resumeOnlineSentences();
        }
    }

    /**
     * Hands the api to other plugins, once the plugin has finished starting.
     * <p>
     * It runs on the main thread at the end of the boot chain, and on no path where the boot failed.
     * Every getter of {@link HomelandSecurityApi} is asked first, as another plugin would ask it, so
     * a plugin that finds the service is handed nothing that is still being built.
     */
    private void registerApi() {
        if (!isEnabled()) {
            return;
        }
        if (lateBootFailed) {
            StyledLog.error(getLogger(), "Boot", "HomelandSecurityApi is not registered, because a step of the boot failed (logged above).");
            return;
        }
        List<String> notBuilt = apiGettersNotBuilt();
        if (!notBuilt.isEmpty()) {
            StyledLog.error(getLogger(), "Boot", "HomelandSecurityApi is not registered, because these are not built: "
                    + String.join(", ", notBuilt)
                    + (pluginSettings().mysql().enabled() ? "" : ". mysql.enabled is false in config.yml, and the records need the database"));
            return;
        }
        getServer().getServicesManager().register(HomelandSecurityApi.class, this, this, ServicePriority.Normal);
        StyledLog.info(getLogger(), "Boot", "Started. Other plugins can now load HomelandSecurityApi.");
    }

    /**
     * Runs one boot step queued for the main thread. A failure is logged and marks the boot failed, so the
     * api registered after it is not: a queued task's exception would otherwise reach only the scheduler.
     */
    private void lateBootStep(@NotNull String what, @NotNull Runnable step) {
        try {
            step.run();
        } catch (RuntimeException failure) {
            lateBootFailed = true;
            StyledLog.error(getLogger(), "Boot", "Could not " + what + ", so HomelandSecurityApi will not be registered", failure);
        }
    }

    /** The getters of {@link HomelandSecurityApi} that throw, because what they hand out is not built yet. */
    private @NotNull List<String> apiGettersNotBuilt() {
        List<String> notBuilt = new ArrayList<>();
        for (Method getter : HomelandSecurityApi.class.getMethods()) {
            // Only a getter can be asked with nothing; ApiRegistrationTest holds that every method is one.
            if (getter.getParameterCount() != 0 || Modifier.isStatic(getter.getModifiers())) {
                continue;
            }
            try {
                getter.invoke(this);
            } catch (InvocationTargetException thrown) {
                notBuilt.add(getter.getName());
            } catch (IllegalAccessException unreachable) {
                throw new IllegalStateException("HomelandSecurityApi." + getter.getName() + " is public, and could not be called", unreachable);
            }
        }
        return notBuilt;
    }

    /**
     * Rehydrates the persisted progress sessions of every loaded investigation.
     * <p>
     * Sessions only live in memory while the server runs, so without this a restart would reset every
     * detective's start time and the inactivity rules would give them a fresh window each boot.
     */
    private @NotNull CompletableFuture<Void> restoreProgressSessions() {
        if (investigationManagerOrNull == null || investigationProgressManagerOrNull == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Only cases that can still be worked have progress worth restoring: SOLVED/COLD sessions
        // are deleted on closure, and restoring them anyway would resurrect leaked ones forever.
        var investigations = investigationManager().investigations().stream()
                .filter(investigation -> investigation.status() == InvestigationStatus.OPEN
                        || investigation.status() == InvestigationStatus.SEARCHED)
                .toList();
        // Read together: one read per case was thousands of them at boot.
        return investigationProgressManager().restoreSessionsForInvestigations(investigations.stream()
                        .map(Investigation::uniqueIdentifier)
                        .toList())
                .thenRun(() -> StyledLog.entry("Progress", "Progress sessions restored")
                        .field("cases", investigations.size())
                        .debug(getLogger()))
                .exceptionally(throwable -> {
                    StyledLog.entry("Progress", "Failed to restore progress sessions")
                            .field("cases", investigations.size())
                            .warn(getLogger(), throwable);
                    return null;
                });
    }

    /**
     * Enables the detective inactivity sweep once every stage it depends on has completed.
     * <p>
     * Arming earlier would let a sweep run against investigations whose progress sessions had not been
     * restored yet, which reads as "nobody has touched this case" and would demote it immediately.
     */
    private void armInactivityEvaluator() {
        InvestigationManagerImp managerImp = investigationManagerOrNull;
        if (managerImp == null) {
            return;
        }

        try {
            if (investigationProgressConfig().hasConflictingInactivityPeriods()) {
                StyledLog.entry("Investigations",
                                "inactive-searched-detective-time is not greater than inactive-open-detective-time."
                                        + " Both periods are measured from the moment the detective started the case, so"
                                        + " searched investigations will go cold as soon as they are searched.")
                        .field("searched", investigationProgressConfig().inactiveSearchedDetectiveTime() + "h")
                        .field("open", investigationProgressConfig().inactiveOpenDetectiveTime() + "h")
                        .warn(getLogger());
            }
        } catch (IllegalStateException notLoaded) {
            StyledLog.warn(getLogger(), "Investigations",
                    "Investigation progress config unavailable; inactivity sweep stays idle.");
            return;
        }

        managerImp.inactivityEvaluator().arm();
        StyledLog.debug(getLogger(), "Investigations", "Detective inactivity sweep armed.");
    }

    private void activateCrimeScenes(@NotNull CompletableFuture<Void> scenesActivated) {
        getServer().getScheduler().runTask(HomelandSecurity.this, () -> {
            try {
                int activated = 0;
                for (Investigation<?, ?> investigation : investigationManager().investigations()) {
                    // Driven by the status itself rather than a hardcoded list, so the enum stays the
                    // single source of truth for which cases keep a live scene.
                    if (investigation.status().requiresActiveScene()) {
                        crimeSceneManager().activateScene(investigation);
                        activated++;
                    }
                    // No else branch: corpse NPCs are built lazily by the first scene spawn, so a
                    // case whose status keeps no scene never puts a body into the world at all.
                }
                StyledLog.debug(getLogger(), "Boot", "Activated " + activated + " crime scene(s) for investigations that require one.");
                scenesActivated.complete(null);
            } catch (Exception e) {
                StyledLog.error(getLogger(), "Boot", "Failed to activate crime scenes", e);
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
        if (investigationManagerOrNull == null) {
            return;
        }

        var investigations = investigationManager().investigations();
        if (investigations.isEmpty()) {
            StyledLog.entry("Investigations", "No stored investigations to load")
                    .field("took", elapsedMillis + "ms")
                    .info(getLogger());
            return;
        }

        int itemClues = 0;
        int totalClues = 0;
        Map<InvestigationStatus, Integer> byStatus = new EnumMap<>(InvestigationStatus.class);

        for (var investigation : investigations) {
            totalClues += investigation.clues().size();
            itemClues += investigation.clueManager().getCluesByType(ItemClue.class).size();
            byStatus.merge(investigation.status(), 1, Integer::sum);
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

        entry.info(getLogger());
    }

    /**
     * Brings the schema up to date before anything reads or writes a table.
     * <p>
     * Blocking on purpose, and placed after the schema is created and
     * before {@link HomelandDatabase#createTables}, which creates the tables. {@code CREATE TABLE IF NOT EXISTS}
     * does nothing to a table that already exists, so this is the only place a change to an existing
     * table can be applied.
     * <p>
     * A failure here stops the boot. A plugin running against a schema it was not built for writes
     * wrong data quietly, which is worse than not starting.
     */
    private void migrateSchema() {
        try {
            new HomelandSecuritySchemaMigrator().migrate(homelandDatabase().dataSource(), getLogger());
        } catch (SQLException e) {
            StyledLog.error(getLogger(), "Boot", "Schema migration failed", e);
            throw new IllegalStateException("Schema migration failed", e);
        }
    }

    private @NotNull CompletableFuture<Void> startDatabase() {
         if (!pluginSettings().mysql().enabled()) {
             StyledLog.warn(getLogger(), "Boot",
                     "MySQL is disabled via config (mysql.enabled=false). Persistence is disabled. the plugin might not work properly");
             investigationManagerOrNull = new InvestigationManagerImp(this);
             return CompletableFuture.completedFuture(null);
         }

        PluginSettings.MysqlSettings mysql = pluginSettings().mysql();
        HomelandDatabase.createDatabaseIfMissing(mysql, getLogger());
        homelandDatabaseOrNull = new HomelandDatabase(mysql, DatabaseMappers.ALL, getLogger());
        migrateSchema();

        MurderInvestigationPersistenceService persistenceService = new MurderInvestigationPersistenceService(
                homelandDatabase(),
                this,
                getLogger(),
                this::investigationLifecycleConfig,
                this::profileService,
                this::investigationManager,
                this::crimeSceneManager,
                this::emergencyManager,
                this::npcManager);

        murderInvestigationPersistenceOrNull = persistenceService;
        recordVoidStore = new RecordVoidStore(homelandDatabase());
        recordVoids = new RecordVoids();

        investigationManagerOrNull = new InvestigationManagerImp(persistenceService, this);
        playerRecordManagerOrNull = new PlayerRecordManagerImp(
                investigationManager(),
                homelandDatabase(),
                jailHistoryLoaded
        );
        StyledLog.debug(getLogger(), "Boot", "InvestigationManager created with persistence support.");

        // Wire up InvestigationProgress persistence repository
        try {
            var progressRepo = new MySqlInvestigationProgressRepository(homelandDatabase());
            Objects.requireNonNull(investigationProgressManagerOrNull, "InvestigationProgressManager is not initialized yet.")
                    .setProgressRepository(progressRepo);
            StyledLog.debug(getLogger(), "Boot", "InvestigationProgressManager configured with MySQL persistence.");
        } catch (Exception ex) {
            StyledLog.warn(getLogger(), "Boot", "Failed to configure InvestigationProgress persistence", ex);
        }

        long[] loadStartedAt = new long[1];
        return homelandDatabase().createTables()
                // The voids and the cases load together: the boot leaves voided cases out in its own
                // query, so neither waits for the other.
                .thenCompose(_ -> {
                    loadStartedAt[0] = System.currentTimeMillis();
                    CompletableFuture<Void> cases = persistenceService.loadAllAsync()
                            .thenRun(() -> logInvestigationLoadSummary(System.currentTimeMillis() - loadStartedAt[0]));
                    return CompletableFuture.allOf(loadRecordVoids(), cases);
                })
                .exceptionally(throwable -> {
                    StyledLog.error(getLogger(), "Boot", "Failed to initialize database", throwable);
                    throw new RuntimeException("Database initialization failed", throwable);
                });
    }

    /** Loads every void into the registry, which is read and changed on the main thread only. */
    private @NotNull CompletableFuture<Void> loadRecordVoids() {
        return Objects.requireNonNull(recordVoidStore, "RecordVoidStore is not initialized yet.").loadAll().thenCompose(loaded -> {
            CompletableFuture<Void> held = new CompletableFuture<>();
            getServer().getScheduler().runTask(this, () -> {
                Objects.requireNonNull(recordVoids, "RecordVoids is not initialized yet.").replaceAll(loaded);
                held.complete(null);
            });
            return held;
        });
    }

    @Override
    public void onDisable() {
        StyledLog.info(getLogger(), "Shutdown", "HomelandSecurity plugin disabled!");

        // First, so no other plugin is handed managers that are being torn down.
        getServer().getServicesManager().unregister(HomelandSecurityApi.class, this);

        if (fightBars != null) {
            fightBars.hideAll();
        }

        // packetevents is its own plugin and outlives this one: a listener left registered keeps
        // this instance alive and runs twice beside its replacement when the plugin is loaded again.
        if (packetEventsAPIOrNull != null) {
            for (PacketListenerAbstract listener : packetListeners) {
                packetEventsAPIOrNull.getEventManager().unregisterListener(listener);
            }
        }
        packetListeners.clear();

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
                    StyledLog.warn(getLogger(), "Shutdown", "Treasury calls still running after "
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
        if (minigameManagerOrNull != null) {
            minigameManagerOrNull.cancelAll();
        }

        // Directions cleans its own sessions when it disables, but this plugin disabling first
        // must not leave its guidances pointing at nothing.
        if (directionServiceOrNull != null) {
            directionServiceOrNull.stopAll();
        }

        // Clean up crime scenes
        if (crimeSceneManagerOrNull != null) {
            crimeSceneManagerOrNull.cleanupAll();
        }

        // Restore replay viewers - gamemode and location - while the server can still move them.
        // The session rows stay behind on purpose; the join-side restore mops up any the async
        // deletes below did not reach before the database disconnected.
        if (replayManagerOrNull != null) {
            try {
                replayManagerOrNull.stopAll();
            } catch (Exception exception) {
                StyledLog.error(getLogger(), "Shutdown", "Failed to stop replays on shutdown", exception);
            }
        }

        // The progress saves asked for above - the take-backs of the searches just cancelled among
        // them - before the writer stops. A save queued behind another of its session reaches the
        // writer only when that one ends, which can be after close() has stopped taking writes.
        if (homelandDatabaseOrNull != null && investigationProgressManagerOrNull != null) {
            try {
                homelandDatabaseOrNull.awaitOnShutdown(investigationProgressManagerOrNull.queuedSaves());
            } catch (Exception exception) {
                StyledLog.error(getLogger(), "Shutdown", "Failed to save investigation progress on shutdown", exception);
            }
        }

        // The jail's sentences and the property room's unstored belongings are the last writes, made
        // once every other write has finished and no retry can start: a claim answered by a write
        // still running can hold belongings back in memory, and only a flush after it stores them.
        // This writes on this thread: the async repository dispatches through the Bukkit scheduler,
        // which rejects new tasks while the plugin is disabling (IllegalPluginAccessException).
        if (homelandDatabaseOrNull != null) {
            JailingManager jailing = jailingManagerOrNull;
            homelandDatabaseOrNull.close(() -> {
                if (jailing != null) {
                    jailing.saveAllSentencesOnShutdown();
                }
            });
        }

        if (packetBrushableManagerOrNull != null) {
            packetBrushableManagerOrNull.restoreAll();
        }

        // Last: flush the journal removes generated by the restores above.
        if (brushableRestoreJournalOrNull != null) {
            brushableRestoreJournalOrNull.close();
        }
    }


    private void registerPacketListeners(PacketListenerAbstract @NotNull ... listeners){
        for (PacketListenerAbstract listener : listeners) {
            packetEventsAPI().getEventManager().registerListener(listener);
            packetListeners.add(listener);
        }
    }

    private void registerListeners(Listener @NotNull ... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }


    @NotNull
    public static HomelandSecurity instance() {
        if(instanceOrNull == null){
            throw new IllegalStateException("HomelandSecurity is not initialized yet.");
        }
        return instanceOrNull;
    }


    @Override
    public @NotNull NPCManager npcManager() {
        return npcManager;
    }

    @Override
    public @NotNull PepperSprayToolConfig pepperSprayToolConfig() {
        PepperSprayToolConfig loaded = pepperSprayToolConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PepperSprayToolConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull BrushableAdapterSettings brushableAdapterConfig() {
        BrushableAdapterSettings loaded = brushableAdapterConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("BrushableAdapterSettings is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull MurderCrimeSceneConfig murderCrimeSceneConfig() {
        MurderCrimeSceneConfig loaded = murderCrimeSceneConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MurderCrimeSceneConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull ToolRegistry toolRegistry() {
        if(toolRegistryOrNull == null){
            throw new IllegalStateException("ToolRegistry is not initialized yet.");
        }
        return toolRegistryOrNull;
    }

    /** Names and skins, covering Java and Bedrock accounts alike. */
    @Override
    public @NotNull ProfileService profileService() {
        if (profileServiceOrNull == null) {
            throw new IllegalStateException("ProfileService is not initialized yet.");
        }
        return profileServiceOrNull;
    }

    /**
     * The profile service's name lookups that fail when they could not be made, for the plugin's own
     * callers that must tell an unreachable name service from nobody by that name.
     */
    @Override
    public @NotNull AccountLookups accountLookups() {
        if (profileServiceOrNull == null) {
            throw new IllegalStateException("ProfileService is not initialized yet.");
        }
        return profileServiceOrNull;
    }

    public @NotNull ClueCollector clueCollector() {
        ClueCollector loaded = clueCollector.get();
        if (loaded == null) {
            throw new IllegalStateException("ClueCollector is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull MurderInvestigationFactory murderInvestigationFactory() {
        if (murderInvestigationFactoryOrNull == null) {
            throw new IllegalStateException("MurderInvestigationFactory is not initialized yet.");
        }
        return murderInvestigationFactoryOrNull;
    }

    @Override
    public @NotNull PacketEventsAPI<?> packetEventsAPI() {
        if (packetEventsAPIOrNull == null) {
            throw new IllegalStateException("PacketEventsAPI is not initialized yet.");
        }
        return packetEventsAPIOrNull;
    }

    @Override
    public @NotNull JailMenuConfigProvider jailMenuConfigProvider() {
        if (jailMenuConfigProviderOrNull == null) {
            throw new IllegalStateException("JailMenuConfigProvider is not initialized yet.");
        }
        return jailMenuConfigProviderOrNull;
    }

    @Override
    public @NotNull DrivenItemClueManager drivenItemClueManager() {
        if (drivenItemClueManagerOrNull == null) {
            throw new IllegalStateException("DrivenItemClueManager is not initialized yet.");
        }
        return drivenItemClueManagerOrNull;
    }

    @Override
    public @NotNull DirectionService directionService() {
        if (directionServiceOrNull == null) {
            throw new IllegalStateException("DirectionService is not initialized yet.");
        }
        return directionServiceOrNull;
    }

    @Override
    public @NotNull PacketBrushableManager packetBrushableManager() {
        if(packetBrushableManagerOrNull == null){
            throw new IllegalStateException("PacketBrushableManager is not initialized yet.");
        }
        return packetBrushableManagerOrNull;
    }

    @Override
    public @NotNull BrushableRestoreJournal brushableRestoreJournal() {
        if (brushableRestoreJournalOrNull == null) {
            throw new IllegalStateException("BrushableRestoreJournal is not initialized yet.");
        }
        return brushableRestoreJournalOrNull;
    }

    @Override
    public @NotNull HelpSettings helpConfig() {
        HelpSettings loaded = helpConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("HelpSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * The plugin's own manager, typed as its implementation so internal code can use what it adds to
     * the published interface, such as {@link InvestigationManagerImp#investigationsView()}.
     */
    @Override
    public @NotNull InvestigationManagerImp investigationManager() {
        if(investigationManagerOrNull == null){
            throw new IllegalStateException("InvestigationManager is not initialized yet.");
        }
        return investigationManagerOrNull;
    }

    @Override
    public @NotNull JailProcessingManager jailProcessingManager(){
        if(jailProcessingManagerOrNull == null){
            throw new IllegalStateException("JailProcessingManager is not initialized yet.");
        }
        return jailProcessingManagerOrNull;
    }

    /**
     * Checks if the InvestigationManager is ready to be used.
     * @return true if the investigation manager is initialized and ready
     */
    @Override
    public boolean isInvestigationManagerReady() {
        return investigationManagerOrNull != null;
    }

    /**
     * Whether the replay manager exists yet. It is built in {@code lateInit}, after listeners
     * that consult it are already registered, so they ask this before reaching for it.
     * @return true if the replay manager is initialized and ready
     */
    @Override
    public boolean isReplayManagerReady() {
        return replayManagerOrNull != null;
    }

    public boolean isPoliceRegionManagerReady(){
        return policeRegionManagerOrNull != null;
    }

    @Override
    public @NotNull HomelandDatabase homelandDatabase() {
        if (homelandDatabaseOrNull == null) throw new IllegalStateException("HomelandDatabase is not initialized.");
        return homelandDatabaseOrNull;
    }

    @NotNull
    @Override
    public FightManager fightManager() {
        if (fightManagerOrNull == null) throw new IllegalStateException("FightManager is not initialized.");
        return fightManagerOrNull;
    }

    /** How long a fight stays open and how far a hit may be from it; each {@code get()} reads the config as it is then. */
    public @NotNull Supplier<FightLimits> fightLimits() {
        return FightLimits.supplier(this::investigationLifecycleConfig);
    }

    @Override
    public @NotNull InvestigationMenuConfigProvider investigationMenuConfigProvider() {
        if (investigationMenuConfigProviderOrNull == null) {
            throw new IllegalStateException("InvestigationMenuConfigProvider is not initialized yet.");
        }
        return investigationMenuConfigProviderOrNull;
    }

    @Override
    public @NotNull HandCuffsConfig handCuffsConfig() {
        HandCuffsConfig loaded = handCuffsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("HandCuffsConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull BatonToolConfig batonToolConfig() {
        BatonToolConfig loaded = batonToolConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("BatonToolConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull TaserToolConfig taserToolConfig() {
        TaserToolConfig loaded = taserToolConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("TaserToolConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the magnified glass configuration.
     *
     * @return the magnified glass config
     */
    @Override
    public @NotNull MagnifiedGlassConfig magnifiedGlassConfig() {
        MagnifiedGlassConfig loaded = magnifiedGlassConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MagnifiedGlassConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull InvestigationScannerToolConfig investigationScannerToolConfig() {
        InvestigationScannerToolConfig loaded = investigationScannerToolConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationScannerToolConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull InvestigationScannerLocations investigationScannerLocations() {
        if(investigationScannerLocationsExtractorOrNull == null){
            throw new IllegalStateException("InvestigationScanner locations are not loaded yet.");
        }
        return investigationScannerLocationsExtractorOrNull;
    }

    @Override
    public @NotNull ClueSearchInitMenuSettings clueSearchInitMenuConfig() {
        ClueSearchInitMenuSettings loaded = clueSearchInitMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ClueSearchInitMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull InvestigationScannerMainMenuSettings investigationScannerMainMenuConfig() {
        InvestigationScannerMainMenuSettings loaded = investigationScannerMainMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationScannerMainMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PoliceRecordMenuSettings policeRecordMenuConfig() {
        PoliceRecordMenuSettings loaded = policeRecordMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PoliceRecordMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull CriminalRecordMenuSettings criminalRecordMenuConfig() {
        CriminalRecordMenuSettings loaded = criminalRecordMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("CriminalRecordMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull DuelChallengeMenuSettings duelChallengeMenuConfig() {
        DuelChallengeMenuSettings loaded = duelChallengeMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DuelChallengeMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull IncomingDuelMenuSettings incomingDuelMenuConfig() {
        IncomingDuelMenuSettings loaded = incomingDuelMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("IncomingDuelMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull HomeMenuSettings homeMenuConfig() {
        HomeMenuSettings loaded = homeMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("HomeMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull AdminToolsMenuSettings adminToolsMenuConfig() {
        AdminToolsMenuSettings loaded = adminToolsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("AdminToolsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull ScannerListMenuSettings scannerListMenuConfig() {
        ScannerListMenuSettings loaded = scannerListMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ScannerListMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull RemoveScannerConfirmMenuSettings removeScannerConfirmMenuConfig() {
        RemoveScannerConfirmMenuSettings loaded = removeScannerConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("RemoveScannerConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull MinigameListMenuSettings minigameListMenuConfig() {
        MinigameListMenuSettings loaded = minigameListMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MinigameListMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull ShotsMenuSettings shotsMenuConfig() {
        ShotsMenuSettings loaded = shotsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ShotsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull SettingsMenuSettings settingsMenuConfig() {
        SettingsMenuSettings loaded = settingsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("SettingsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull MyStatusMenuSettings myStatusMenuConfig() {
        MyStatusMenuSettings loaded = myStatusMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MyStatusMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerRecordManager playerRecordManager() {
        if (playerRecordManagerOrNull == null) {
            throw new IllegalStateException("PlayerRecordManager is not initialized yet.");
        }
        return playerRecordManagerOrNull;
    }

    @Override
    public @NotNull RegionService regionService() {
        if (regionServiceOrNull == null) {
            throw new IllegalStateException("RegionService is not initialized yet.");
        }
        return regionServiceOrNull;
    }

    @Override
    public @NotNull PoliceRegionManager policeRegionManager() {
        if (policeRegionManagerOrNull == null) {
            throw new IllegalStateException("PoliceRegionManager is not initialized yet.");
        }
        return policeRegionManagerOrNull;
    }

    /**
     * Gets the investigation progress configuration.
     *
     * @return the investigation progress config
     */
    @Override
    public @NotNull InvestigationProgressSettings investigationProgressConfig() {
        InvestigationProgressSettings loaded = investigationProgressConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationProgressSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the investigation access helper for checking detective access and progress.
     *
     * @return the investigation access helper
     */
    @Override
    public @NotNull InvestigationAccessHelper investigationAccessHelper() {
        if (investigationAccessHelperOrNull == null) {
            throw new IllegalStateException("InvestigationAccessHelper is not initialized yet.");
        }
        return investigationAccessHelperOrNull;
    }

    /**
     * Gets the resolver that tracks which death a player may report as its victim.
     *
     * @return the own-death target resolver
     */
    @Override
    public @NotNull OwnDeathTargetResolver ownDeathTargetResolver() {
        if (ownDeathTargetResolverOrNull == null) {
            throw new IllegalStateException("OwnDeathTargetResolver is not initialized yet.");
        }
        return ownDeathTargetResolverOrNull;
    }

    /**
     * Gets the emergency targeting configuration.
     *
     * @return the emergency targeting config
     */
    @Override
    public @NotNull EmergencyTargetingSettings emergencyTargetingConfig() {
        EmergencyTargetingSettings loaded = emergencyTargetingConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("EmergencyTargetingSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the minigame manager.
     *
     * @return the minigame manager
     */
    @Override
    public @NotNull MinigameManager minigameManager() {
        if (minigameManagerOrNull == null) {
            throw new IllegalStateException("MinigameManager is not initialized yet.");
        }
        return minigameManagerOrNull;
    }

    /**
     * Gets the bail configuration: rate, currency and price formatting.
     *
     * @return the bail config
     */
    @Override
    public @NotNull BailConfig bailConfig() {
        BailConfig loaded = bailConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("BailConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the service that prices and sells the remainder of a jail sentence.
     *
     * @return the bail service
     */
    @Override
    public @NotNull BailService bailService() {
        if (bailServiceOrNull == null) {
            throw new IllegalStateException("BailService is not initialized yet.");
        }
        return bailServiceOrNull;
    }

    /**
     * Gets the surrender configuration: whether turning yourself in is on offer, and what it costs.
     *
     * @return the surrender config
     */
    public @NotNull SurrenderConfig surrenderConfig() {
        SurrenderConfig loaded = surrenderConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("SurrenderConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the wanted-star configuration: how a wanted level converts to stars, and how one reads.
     *
     * @return the wanted stars config
     */
    public @NotNull WantedStarsConfig wantedStarsConfig() {
        WantedStarsConfig loaded = wantedStarsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedStarsConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the service that prices a surrender and books the surrendering player in.
     *
     * @return the surrender service
     */
    public @NotNull SurrenderService surrenderService() {
        if (surrenderServiceOrNull == null) {
            throw new IllegalStateException("SurrenderService is not initialized yet.");
        }
        return surrenderServiceOrNull;
    }

    /**
     * Gets the processing-room guide configuration.
     *
     * @return the guide config
     */
    public @NotNull ProcessingGuideSettings processingGuideConfig() {
        ProcessingGuideSettings loaded = processingGuideConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ProcessingGuideSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the manager guiding officers to processing rooms.
     *
     * @return the guide manager
     */
    @Override
    public @NotNull ProcessingGuideManager processingGuideManager() {
        if (processingGuideManagerOrNull == null) {
            throw new IllegalStateException("ProcessingGuideManager is not initialized yet.");
        }
        return processingGuideManagerOrNull;
    }

    /**
     * Gets the tracking compass texts and cadences.
     *
     * @return the tracking config
     */
    public @NotNull PlayerTrackingSettings playerTrackingConfig() {
        PlayerTrackingSettings loaded = playerTrackingConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerTrackingSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the manager steering officers towards tracked wanted players.
     *
     * @return the tracking manager
     */
    @Override
    public @NotNull PlayerTrackingManager playerTrackingManager() {
        if (playerTrackingManagerOrNull == null) {
            throw new IllegalStateException("PlayerTrackingManager is not initialized yet.");
        }
        return playerTrackingManagerOrNull;
    }

    /**
     * Gets the texts and cadences of the detective step system.
     *
     * @return the steps config
     */
    @Override
    public @NotNull InvestigationStepsConfig investigationStepsConfig() {
        InvestigationStepsConfig loaded = investigationStepsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationStepsConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the manager walking detectives through their investigations' steps.
     *
     * @return the step manager
     */
    @Override
    public @NotNull DetectiveStepManager detectiveStepManager() {
        if (detectiveStepManagerOrNull == null) {
            throw new IllegalStateException("DetectiveStepManager is not initialized yet.");
        }
        return detectiveStepManagerOrNull;
    }

    /**
     * Gets the service that takes money from players.
     * <p>
     * Never null and never throws: without Vault it is an implementation that refuses every charge,
     * so callers only ever have to handle a refusal.
     *
     * @return the economy service
     */
    public @NotNull EconomyService economyService() {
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
    public @NotNull OfflineMessageService offlineMessageService() {
        return offlineMessageService;
    }

    /**
     * Gets the murder clue capture minigame configuration.
     *
     * @return the minigame config
     */
    @Override
    public @NotNull MurderClueCaptureMinigameSettings murderClueCaptureMinigameConfig() {
        MurderClueCaptureMinigameSettings loaded = murderClueCaptureMinigameConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MurderClueCaptureMinigameSettings is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull JailingManager jailingManager() {
        if (jailingManagerOrNull == null) {
            throw new IllegalStateException("JailingManager is not initialized yet.");
        }
        return jailingManagerOrNull;
    }

    @Override
    public @NotNull CaseTeardown caseTeardown() {
        if (caseTeardownOrNull == null) {
            throw new IllegalStateException("CaseTeardown is not initialized yet.");
        }
        return caseTeardownOrNull;
    }

    @Override
    public @NotNull CrimeSceneManager crimeSceneManager() {
        if (crimeSceneManagerOrNull == null) {
            throw new IllegalStateException("CrimeSceneManager is not initialized yet.");
        }
        return crimeSceneManagerOrNull;
    }

    @Override
    public @NotNull NexoService nexoService() {
        if(nexoServiceOrNull == null){
            throw new IllegalStateException("NexoService is not initialized yet.");
        }
        return nexoServiceOrNull;
    }

    @Override
    public @NotNull EmergencyManager emergencyManager() {
        if (emergencyManagerOrNull == null) {
            throw new IllegalStateException("EmergencyManager is not initialized yet.");
        }
        return emergencyManagerOrNull;
    }

    @Override
    public @NotNull InvestigationProgressManager investigationProgressManager() {
        if (investigationProgressManagerOrNull == null) {
            throw new IllegalStateException("InvestigationProgressManager is not initialized yet.");
        }
        return investigationProgressManagerOrNull;
    }

    /**
     * Gets the service that owns the investigation status transitions tied to detective assignment:
     * claiming a reported case, releasing an abandoned one and closing a searched one as cold.
     *
     * @return the investigation lifecycle service
     */
    @Override
    public @NotNull InvestigationLifecycleService investigationLifecycleService() {
        if (investigationLifecycleServiceOrNull == null) {
            throw new IllegalStateException("InvestigationLifecycleService is not initialized yet.");
        }
        return investigationLifecycleServiceOrNull;
    }

    /**
     * Gets the service that notifies detectives about changes to the investigations they hold.
     *
     * @return the detective notification service
     */
    @Override
    public @NotNull DetectiveNotificationService detectiveNotificationService() {
        if (detectiveNotificationServiceOrNull == null) {
            throw new IllegalStateException("DetectiveNotificationService is not initialized yet.");
        }
        return detectiveNotificationServiceOrNull;
    }

    /**
     * Gets the detective notification message templates.
     *
     * @return the detective notification config
     */
    @Override
    public @NotNull CaseBoardMenuConfig caseBoardMenuConfig() {
        CaseBoardMenuConfig loaded = caseBoardMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("CaseBoardMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    public @NotNull VictimNotificationSettings victimNotificationConfig() {
        VictimNotificationSettings loaded = victimNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VictimNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    public @NotNull VictimNotificationService victimNotificationService() {
        if (victimNotificationServiceOrNull == null) {
            victimNotificationServiceOrNull = new VictimNotificationServiceImp(this, this::offlineMessageService, this::victimNotificationConfig);
        }
        return victimNotificationServiceOrNull;
    }

    public @NotNull DetectiveNotificationSettings detectiveNotificationConfig() {
        DetectiveNotificationSettings loaded = detectiveNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DetectiveNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the service that notifies prisoners and officers about jail sentence events.
     *
     * @return the jail notification service
     */
    @Override
    public @NotNull JailNotificationService jailNotificationService() {
        if (jailNotificationServiceOrNull == null) {
            throw new IllegalStateException("JailNotificationService is not initialized yet.");
        }
        return jailNotificationServiceOrNull;
    }

    /**
     * Gets the jailing configuration: serving-task timings and allowed jail-exit methods.
     *
     * @return the jailing config
     */
    public @NotNull JailingSettings jailingConfig() {
        JailingSettings loaded = jailingConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("JailingSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Pays police work out of a government treasury. Never null; without Treasury every payout is
     * {@code UNAVAILABLE} rather than a silent success.
     */
    @Override
    public @NotNull PayoutService payoutService() {
        return payoutService;
    }

    /** Turns police work into a payout: what it is worth, who funds it, what the ledger says. */
    public @NotNull PolicePayouts policePayouts() {
        if (policePayoutsOrNull == null) {
            throw new IllegalStateException("PolicePayouts is not initialized yet.");
        }
        return policePayoutsOrNull;
    }

    /** Resolves which government funds police work at a given place. */
    public @NotNull PayingGovernment payingGovernment() {
        if (payingGovernmentOrNull == null) {
            throw new IllegalStateException("PayingGovernment is not initialized yet.");
        }
        return payingGovernmentOrNull;
    }

    /** Delivers payout lines, with the offline mailbox fallback. */
    public @NotNull PayoutNotificationServiceImp payoutNotificationService() {
        if (payoutNotificationServiceOrNull == null) {
            throw new IllegalStateException("PayoutNotificationService is not initialized yet.");
        }
        return payoutNotificationServiceOrNull;
    }

    public @NotNull PayoutNotificationSettings payoutNotificationConfig() {
        PayoutNotificationSettings loaded = payoutNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PayoutNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    /** Broadcasts to officers on duty about who is wanted. */
    public @NotNull OfficerNotificationServiceImp officerNotificationService() {
        if (officerNotificationServiceOrNull == null) {
            throw new IllegalStateException("OfficerNotificationService is not initialized yet.");
        }
        return officerNotificationServiceOrNull;
    }

    public @NotNull OfficerNotificationSettings officerNotificationConfig() {
        OfficerNotificationSettings loaded = officerNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("OfficerNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    public @NotNull WantedWorldsConfig wantedWorldsConfig() {
        WantedWorldsConfig loaded = wantedWorldsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedWorldsConfig is not initialized yet.");
        }
        return loaded;
    }

    /** Fines levied at jailings, and the debts left unpaid. */
    public @NotNull FineDebts fineDebts() {
        if (fineDebtsOrNull == null) {
            throw new IllegalStateException("FineDebts is not initialized yet.");
        }
        return fineDebtsOrNull;
    }

    /**
     * The eraser, or empty while it is not up: it needs the records, the jail and the database, so a
     * server where any of those failed to start has none.
     */
    @Override
    public @NotNull Optional<CaseRecordEraser> findCaseRecordEraser() {
        return Optional.ofNullable(caseRecordEraser);
    }

    /**
     * The voider, or empty while voiding is not ready. It is built only once the voids are loaded and
     * the eraser, the jail and the database are up, so its being here is the one sign that voiding
     * can start. Each way into voiding asks this, and hands the voider on to what it opens.
     */
    @Override
    public @NotNull Optional<RecordVoider> findRecordVoider() {
        return Optional.ofNullable(recordVoider);
    }

    /** The fine debts, or empty until they have loaded. */
    @Override
    public @NotNull Optional<FineDebts> findFineDebts() {
        return Optional.ofNullable(fineDebtsOrNull);
    }

    /** The emergency manager, or empty until it has been built. */
    @Override
    public @NotNull Optional<EmergencyManager> findEmergencyManager() {
        return Optional.ofNullable(emergencyManagerOrNull);
    }

    /** The investigation manager, or empty until it has been built. */
    @Override
    public @NotNull Optional<InvestigationManager> findInvestigationManager() {
        return Optional.ofNullable(investigationManagerOrNull);
    }

    /** The jailing manager, or empty until it has been built. */
    @Override
    public @NotNull Optional<JailingManager> findJailingManager() {
        return Optional.ofNullable(jailingManagerOrNull);
    }

    /** The surrender service, or empty until the jail services have been built. */
    @Override
    public @NotNull Optional<SurrenderService> findSurrenderService() {
        return Optional.ofNullable(surrenderServiceOrNull);
    }

    /** The kill limit settings, or empty until they have loaded. */
    @Override
    public @NotNull Optional<KillLimitSettings> findKillLimitConfig() {
        return Optional.ofNullable(killLimitConfig.get());
    }

    /** The kill limit counters, or empty until they have been built. */
    @Override
    public @NotNull Optional<KillLimitManager> findKillLimitManager() {
        return Optional.ofNullable(killLimitManagerOrNull);
    }

    /** The direction service, or empty until it has been built. */
    @Override
    public @NotNull Optional<DirectionService> findDirectionService() {
        return Optional.ofNullable(directionServiceOrNull);
    }

    /** The replay manager, or empty until it has been built. */
    @Override
    public @NotNull Optional<ReplayManager> findReplayManager() {
        return Optional.ofNullable(replayManagerOrNull);
    }

    /** The detective step manager, or empty until it has been built. */
    @Override
    public @NotNull Optional<DetectiveStepManager> findDetectiveStepManager() {
        return Optional.ofNullable(detectiveStepManagerOrNull);
    }

    /** Loads and builds murder cases; review uses it to read one voided case back. */
    @Override
    public @NotNull MurderInvestigationPersistenceService murderInvestigationPersistence() {
        if (murderInvestigationPersistenceOrNull == null) {
            throw new IllegalStateException("MurderInvestigationPersistenceService is not initialized yet.");
        }
        return murderInvestigationPersistenceOrNull;
    }

    /**
     * The settings of the Voided list, the void review screen and its two confirmations, as loaded
     * from {@code menu-config/investigation/}. Read at dialog build time, never held:
     * {@code /hs reload} swaps the instances.
     */
    @Override
    public @NotNull VoidedListMenuSettings voidedListMenuConfig() {
        VoidedListMenuSettings loaded = voidedListMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VoidedListMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull VoidHeadingSettings voidHeadingConfig() {
        VoidHeadingSettings loaded = voidHeadingConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VoidHeadingConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull VoidDetailMenuSettings voidDetailMenuConfig() {
        VoidDetailMenuSettings loaded = voidDetailMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VoidDetailMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull ReinstateVoidConfirmMenuSettings reinstateVoidConfirmMenuConfig() {
        ReinstateVoidConfirmMenuSettings loaded = reinstateVoidConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReinstateVoidConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull DeleteVoidedCaseConfirmMenuSettings deleteVoidedCaseConfirmMenuConfig() {
        DeleteVoidedCaseConfirmMenuSettings loaded = deleteVoidedCaseConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DeleteVoidedCaseConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull FineCollectionService fineCollectionService() {
        return fineCollectionService;
    }

    public @NotNull FinesSettings finesConfig() {
        FinesSettings loaded = finesConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("FinesSettings is not initialized yet.");
        }
        return loaded;
    }

    public @NotNull PayoutsSettings payoutsConfig() {
        PayoutsSettings loaded = payoutsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PayoutsSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the permission-group lists applied on the jailing and fugitive transitions.
     *
     * @return the permissions config
     */
    public @NotNull PermissionsSettings permissionsConfig() {
        PermissionsSettings loaded = permissionsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PermissionsSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * The LuckPerms bridge for permission and group changes on players, online or offline.
     * Always constructed; without LuckPerms every call is a quiet no-op, warned once.
     *
     * @return the permission service
     */
    public @NotNull PermissionService permissionService() {
        if (permissionServiceOrNull == null) {
            throw new IllegalStateException("PermissionService is not initialized yet.");
        }
        return permissionServiceOrNull;
    }

    /**
     * The per-player performance mode: scene corpses render only inside their scene while it is
     * on. Constructed with the plugin, so always present.
     *
     * @return the performance mode manager
     */
    @Override
    public @NotNull PerformanceModeManager performanceModeManager() {
        if (performanceModeManagerOrNull == null) {
            throw new IllegalStateException("PerformanceModeManager is not initialized yet.");
        }
        return performanceModeManagerOrNull;
    }

    /**
     * Gets the kill limit caps and decay periods.
     *
     * @return the kill limit config
     */
    public @NotNull KillLimitSettings killLimitConfig() {
        KillLimitSettings loaded = killLimitConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("KillLimitSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the kill limit counters: who may still hurt whom, and for how long the blocks hold.
     *
     * @return the kill limit manager
     */
    public @NotNull KillLimitManager killLimitManager() {
        if (killLimitManagerOrNull == null) {
            throw new IllegalStateException("KillLimitManager is not initialized yet.");
        }
        return killLimitManagerOrNull;
    }

    /**
     * Gets the replay configuration: playback cadence, speed bounds, reconstruction tuning.
     *
     * @return the replay config
     */
    @Override
    public @NotNull ReplaySettings replayConfig() {
        ReplaySettings loaded = replayConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReplaySettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * How a replay actor's body behaves: gravity, steps, climbs, collision and look.
     *
     * @return the replay actor physics config
     */
    public @NotNull ReplayActorPhysicsSettings replayActorPhysicsConfig() {
        ReplayActorPhysicsSettings loaded = replayActorPhysicsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReplayActorPhysicsSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * What the reconstruction infers from recorded attacks, and what counts as activity.
     *
     * @return the replay reconstruction config
     */
    public @NotNull ReplayReconstructionSettings replayReconstructionConfig() {
        ReplayReconstructionSettings loaded = replayReconstructionConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReplayReconstructionSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * How the replay camera ride is authored: framing, sight lines, smoothness.
     *
     * @return the camera path config
     */
    public @NotNull CameraPathSettings cameraPathConfig() {
        CameraPathSettings loaded = cameraPathConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("CameraPathSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * What happens to the player behind the replay camera: mode, seat rules.
     *
     * @return the replay camera config
     */
    public @NotNull ReplayCameraSettings replayCameraConfig() {
        ReplayCameraSettings loaded = replayCameraConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReplayCameraSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Budgets and reach of a walkable-route search.
     *
     * @return the pathfinding config
     */
    public @NotNull PathfindingSettings pathfindingConfig() {
        PathfindingSettings loaded = pathfindingConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PathfindingSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the replay manager: every running replay and every viewer session.
     *
     * @return the replay manager
     */
    @Override
    public @NotNull ReplayManager replayManager() {
        if (replayManagerOrNull == null) {
            throw new IllegalStateException("ReplayManager is not initialized yet.");
        }
        return replayManagerOrNull;
    }

    /**
     * Gets the pathfinding service replay actors walk by, so they do not stroll through walls.
     *
     * @return the pathfinding service
     */
    public @NotNull PathfindingService pathfindingService() {
        if (pathfindingServiceOrNull == null) {
            throw new IllegalStateException("PathfindingService is not initialized yet.");
        }
        return pathfindingServiceOrNull;
    }

    /**
     * Which of a crime scene's clue spots a detective could actually walk to, so a search cannot
     * start with evidence buried somewhere unreachable.
     *
     * @return the scene reachability service
     */
    @Override
    public @NotNull SceneReachability sceneReachability() {
        if (sceneReachabilityOrNull == null) {
            throw new IllegalStateException("SceneReachability is not initialized yet.");
        }
        return sceneReachabilityOrNull;
    }

    /**
     * Who has consented to being killed, so their death opens no case.
     *
     * @return the kill consent manager
     */
    @Override
    public @NotNull KillConsentManager killConsentManager() {
        if (killConsentManagerOrNull == null) {
            throw new IllegalStateException("KillConsentManager is not initialized yet.");
        }
        return killConsentManagerOrNull;
    }

    /**
     * Who is duelling whom, so a kill between two duellists opens no case.
     *
     * @return the duel manager
     */
    @Override
    public @NotNull DuelManager duelManager() {
        if (duelManagerOrNull == null) {
            throw new IllegalStateException("DuelManager is not initialized yet.");
        }
        return duelManagerOrNull;
    }

    /**
     * Whether killing somebody somewhere would be a crime, asked the same way by a death, the kill
     * limit and the fight notices.
     *
     * @return the crime scope
     */
    public @NotNull CrimeScope crimeScope() {
        if (crimeScopeOrNull == null) {
            throw new IllegalStateException("CrimeScope is not initialized yet.");
        }
        return crimeScopeOrNull;
    }

    /**
     * How long duel challenges wait and duels last.
     *
     * @return the duel config
     */
    public @NotNull DuelSettings duelConfig() {
        DuelSettings loaded = duelConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DuelSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the jail notification message templates.
     *
     * @return the jail notification config
     */
    public @NotNull JailNotificationSettings jailNotificationConfig() {
        JailNotificationSettings loaded = jailNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("JailNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    /** Which Discord webhooks hear about which events, and how each event reads. */
    public @NotNull DiscordWebhookConfig discordWebhookConfig() {
        DiscordWebhookConfig loaded = discordWebhookConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DiscordWebhookConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the jail mine configuration: which blocks reduce a sentence and by how much.
     *
     * @return the jail mine config
     */
    public @NotNull JailMineConfig jailMineConfig() {
        JailMineConfig loaded = jailMineConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("JailMineConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the celebration configuration played when a detective closes a case as solved.
     *
     * @return the investigation celebration config
     */
    @Override
    public @NotNull InvestigationCelebrationConfig investigationCelebrationConfig() {
        InvestigationCelebrationConfig loaded = investigationCelebrationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationCelebrationConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the service that notifies players about tool events (cooldowns).
     *
     * @return the tool notification service
     */
    @Override
    public @NotNull ToolNotificationService toolNotificationService() {
        if (toolNotificationServiceOrNull == null) {
            throw new IllegalStateException("ToolNotificationService is not initialized yet.");
        }
        return toolNotificationServiceOrNull;
    }

    /**
     * Gets the tool notification message templates.
     *
     * @return the tool notification config
     */
    public @NotNull ToolNotificationSettings toolNotificationConfig() {
        ToolNotificationSettings loaded = toolNotificationConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ToolNotificationSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * @return the claim-case confirmation config, shown before a detective takes a case
     */
    @Override
    public @NotNull ClaimCaseConfirmMenuSettings claimCaseConfirmMenuConfig() {
        ClaimCaseConfirmMenuSettings loaded = claimCaseConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ClaimCaseConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull AuditEntryMenuSettings auditEntryMenuConfig() {
        AuditEntryMenuSettings loaded = auditEntryMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("AuditEntryMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull AdminSearchMenuSettings adminSearchMenuConfig() {
        AdminSearchMenuSettings loaded = adminSearchMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("AdminSearchMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull ScannerAnalysisSettings scannerAnalysisConfig() {
        ScannerAnalysisSettings loaded = scannerAnalysisConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ScannerAnalysisSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the colours and sizes every dialog shares.
     *
     * @return the dialog style
     */
    @Override
    public @NotNull DialogStyle dialogStyle() {
        DialogStyle loaded = dialogStyle.get();
        if (loaded == null) {
            throw new IllegalStateException("DialogStyle is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the locked feature notification dialog configuration.
     * Shows a message when a detective tries to access a feature they haven't progressed to yet.
     *
     * @return the locked feature notification dialog config
     */
    @Override
    public @NotNull LockedFeatureNotificationDialogSettings lockedFeatureNotificationDialogConfig() {
        LockedFeatureNotificationDialogSettings loaded = lockedFeatureNotificationDialogConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("LockedFeatureNotificationDialogConfig is not initialized yet.");
        }
        return loaded;
    }

    /** The firearms plugin being listened to, or the null object when there is none. Never null. */
    @Override
    public @NotNull FirearmIntegration firearmIntegration() {
        return firearmIntegration;
    }

    /** The worker that judges missed shots. Built in onEnable, so not null once the plugin is enabled. */
    @Override
    public @NotNull ShotIntentPipeline shotIntentPipeline() {
        if (shotIntentPipelineOrNull == null) {
            throw new IllegalStateException("ShotIntentPipeline is not initialized yet.");
        }
        return shotIntentPipelineOrNull;
    }

    /**
     * The recorder every attack is written by, for the death to ask what it wrote.
     *
     * @return the fight recorder
     */
    public @NotNull FightRecorder fightRecorder() {
        if (fightRecorderOrNull == null) {
            throw new IllegalStateException("FightRecorder is not initialized yet.");
        }
        return fightRecorderOrNull;
    }

    /** Hits a weapon plugin has reported and the damage event has not yet consumed. */
    @Override
    public @NotNull PendingWeaponHits pendingWeaponHits() {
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
            return clueCollector().clueCollectorConfig().isInvestigationWorld(world);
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
    @Override
    public @NotNull InvestigationLifecycleSettings investigationLifecycleConfig() {
        InvestigationLifecycleSettings loaded = investigationLifecycleConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("InvestigationLifecycleSettings is not initialized yet.");
        }
        return loaded;
    }

    public @NotNull PoliceRegionsSettings policeRegionsConfig(){
        PoliceRegionsSettings loaded = policeRegionsConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PoliceRegionsSettings is not initialized yet.");
        }
        return loaded;
    }

    /**
     * The shipped config files and the operator's copies of them. Built on first use rather than in
     * a field initializer: the data folder and the jar are only known once the plugin is loaded.
     */
    public @NotNull BundledYaml bundledYaml() {
        if (bundledYamlOrNull == null) {
            bundledYamlOrNull = new BundledYaml(getDataFolder().toPath(), BundledResources.jar(getFile(), path -> Optional.ofNullable(getResource(path))));
        }
        return bundledYamlOrNull;
    }

    /**
     * Gets the registry of every plugin configuration. Populated on the first config load.
     */
    @Override
    public @NotNull ConfigManager configManager() {
        if (configManagerOrNull == null) {
            throw new IllegalStateException("ConfigManager is not initialized yet.");
        }
        return configManagerOrNull;
    }

    @Override
    public @NotNull List<String> configNames() {
        return configManager().configNames();
    }

    public @NotNull PoliceRegionFlagRegistry policeRegionFlagRegister(){
        if(policeRegionFlagRegistryOrNull == null){
            throw new IllegalStateException("PoliceRegionFlagRegister is not initialized yet.");
        }

        return policeRegionFlagRegistryOrNull;
    }

    @Override
    public @NotNull WantedEntryMenuSettings wantedEntryMenuConfig(){
        WantedEntryMenuSettings loaded = wantedEntryMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedEntryMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull WantedListMenuSettings wantedListMenuConfig(){
        WantedListMenuSettings loaded = wantedListMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedListMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull WantedCreateMenuSettings wantedCreateMenuConfig(){
        WantedCreateMenuSettings loaded = wantedCreateMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedCreateMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull DeleteChargeConfirmMenuSettings deleteChargeConfirmMenuConfig() {
        DeleteChargeConfirmMenuSettings loaded = deleteChargeConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DeleteChargeConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull VoidChargeConfirmMenuSettings voidChargeConfirmMenuConfig(){
        VoidChargeConfirmMenuSettings loaded = voidChargeConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VoidChargeConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the void case confirmation's settings, as loaded from
     * {@code menu-config/investigation/void-case-confirm-menu.yml}. Read at dialog build time, never
     * held: {@code /hs reload} swaps the instance.
     */
    @Override
    public @NotNull VoidCaseConfirmMenuSettings voidCaseConfirmMenuConfig() {
        VoidCaseConfirmMenuSettings loaded = voidCaseConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("VoidCaseConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Gets the replay settings menu configuration, as loaded from
     * {@code menu-config/replay/replay-settings-menu.yml}. Read at dialog build time, never held:
     * {@code /hs reload} swaps the instance.
     *
     * @return the replay settings menu config
     */
    @Override
    public @NotNull ReplaySettingsMenuSettings replaySettingsMenuConfig() {
        ReplaySettingsMenuSettings loaded = replaySettingsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("ReplaySettingsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    /**
     * Whether player records can be read yet. Without the database the manager is never built, so
     * callers that only want to refuse gracefully probe this instead of catching from the getter.
     *
     * @return true once records are available
     */
    @Override
    public boolean isPlayerRecordManagerReady() {
        return playerRecordManagerOrNull != null;
    }

    @Override
    public @NotNull WantedLevelHistoryMenuSettings wantedLevelHistoryMenuConfig(){
        WantedLevelHistoryMenuSettings loaded = wantedLevelHistoryMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("WantedLevelHistoryMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull MyDebtsMenuSettings myDebtsMenuConfig() {
        MyDebtsMenuSettings loaded = myDebtsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("MyDebtsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PayAllConfirmMenuSettings payAllConfirmMenuConfig() {
        PayAllConfirmMenuSettings loaded = payAllConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PayAllConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull OutstandingDebtsMenuSettings outstandingDebtsMenuConfig() {
        OutstandingDebtsMenuSettings loaded = outstandingDebtsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("OutstandingDebtsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull DebtDetailMenuSettings debtDetailMenuConfig() {
        DebtDetailMenuSettings loaded = debtDetailMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("DebtDetailMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerFileMenuSettings playerFileMenuConfig() {
        PlayerFileMenuSettings loaded = playerFileMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerFileMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerFileCasesMenuSettings playerFileCasesMenuConfig() {
        PlayerFileCasesMenuSettings loaded = playerFileCasesMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerFileCasesMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerDebtsMenuSettings playerDebtsMenuConfig() {
        PlayerDebtsMenuSettings loaded = playerDebtsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerDebtsMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerActionConfirmMenuSettings playerActionConfirmMenuConfig() {
        PlayerActionConfirmMenuSettings loaded = playerActionConfirmMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerActionConfirmMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull AdjustSentenceMenuSettings adjustSentenceMenuConfig() {
        AdjustSentenceMenuSettings loaded = adjustSentenceMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("AdjustSentenceMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull PlayerLookupMenuSettings playerLookupMenuConfig() {
        PlayerLookupMenuSettings loaded = playerLookupMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("PlayerLookupMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull RecordInvestigationListMenuSettings recordInvestigationListMenuConfig(){
        RecordInvestigationListMenuSettings loaded = recordInvestigationListMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("RecordInvestigationListMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull RecordInvestigationEntryMenuSettings recordInvestigationEntryMenuConfig(){
        RecordInvestigationEntryMenuSettings loaded = recordInvestigationEntryMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("RecordInvestigationEntryMenuConfig is not initialized yet.");
        }
        return loaded;
    }

    @Override
    public @NotNull EmergencyCallsMenuSettings emergencyCallsMenuConfig() {
        EmergencyCallsMenuSettings loaded = emergencyCallsMenuConfig.get();
        if (loaded == null) {
            throw new IllegalStateException("EmergencyCallsMenuConfig is not initialized yet.");
        }
        return loaded;
    }


    // The plugin as each feature sees it. A class takes its feature's host, never this class.

    @Override
    public @NotNull Plugin plugin() {
        return this;
    }

    @Override
    public @NotNull FineHost fineHost() {
        return this;
    }

    @Override
    public @NotNull InvestigationHost investigationHost() {
        return this;
    }

    @Override
    public @NotNull JailHost jailHost() {
        return this;
    }

    @Override
    public @NotNull RecordHost recordHost() {
        return this;
    }
}
