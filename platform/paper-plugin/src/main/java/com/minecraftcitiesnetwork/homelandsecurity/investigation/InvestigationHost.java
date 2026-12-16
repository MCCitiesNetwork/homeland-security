package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.SceneReachability;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenuConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueSearchInitMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.BrushableAdapterSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.BrushableRestoreJournal;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.ClaimCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearchMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationCelebrationConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MurderClueCaptureMinigameSettings;
import com.minecraftcitiesnetwork.homelandsecurity.profile.AccountLookups;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What the investigation feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface InvestigationHost extends CommandHost, DialogHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    /** The same plugin, as the record feature sees it. */
    @NotNull RecordHost recordHost();

    @NotNull AccountLookups accountLookups();

    @NotNull AdminSearchMenuSettings adminSearchMenuConfig();

    @NotNull BrushableAdapterSettings brushableAdapterConfig();

    @NotNull BrushableRestoreJournal brushableRestoreJournal();

    @NotNull CaseBoardMenuConfig caseBoardMenuConfig();

    @NotNull CaseTeardown caseTeardown();

    @NotNull CrimeSceneManager crimeSceneManager();

    @NotNull ClaimCaseConfirmMenuSettings claimCaseConfirmMenuConfig();

    @NotNull ClueSearchInitMenuSettings clueSearchInitMenuConfig();

    @NotNull DetectiveNotificationService detectiveNotificationService();

    /** What a detective is told, and the reasons given when a case is taken off them. */
    @NotNull DetectiveNotificationSettings detectiveNotificationConfig();

    @NotNull DetectiveStepManager detectiveStepManager();

    @NotNull DialogStyle dialogStyle();

    @NotNull EmergencyManager emergencyManager();

    @NotNull Optional<CaseRecordEraser> findCaseRecordEraser();

    @NotNull Optional<DirectionService> findDirectionService();

    @NotNull Optional<InvestigationManager> findInvestigationManager();

    @NotNull Optional<RecordVoider> findRecordVoider();

    @NotNull Optional<ReplayManager> findReplayManager();

    @NotNull HomelandDatabase homelandDatabase();

    @NotNull InvestigationAccessHelper investigationAccessHelper();

    @NotNull InvestigationCelebrationConfig investigationCelebrationConfig();

    @NotNull InvestigationLifecycleSettings investigationLifecycleConfig();

    @NotNull InvestigationLifecycleService investigationLifecycleService();

    @NotNull InvestigationManagerImp investigationManager();

    @NotNull InvestigationMenuConfigProvider investigationMenuConfigProvider();

    @NotNull InvestigationProgressSettings investigationProgressConfig();

    @NotNull InvestigationProgressManager investigationProgressManager();

    @NotNull InvestigationStepsConfig investigationStepsConfig();

    @NotNull MinigameManager minigameManager();

    @NotNull MurderClueCaptureMinigameSettings murderClueCaptureMinigameConfig();

    boolean isInvestigationManagerReady();

    @NotNull PacketBrushableManager packetBrushableManager();

    @NotNull PacketEventsAPI<?> packetEventsAPI();

    @NotNull PayoutService payoutService();

    @NotNull PerformanceModeManager performanceModeManager();

    @NotNull ProfileService profileService();

    @NotNull SceneReachability sceneReachability();

    @NotNull VoidedListMenuSettings voidedListMenuConfig();
}
