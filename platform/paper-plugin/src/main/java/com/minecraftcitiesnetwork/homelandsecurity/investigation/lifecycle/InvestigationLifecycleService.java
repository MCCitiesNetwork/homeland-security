package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import org.bukkit.entity.Player;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.role.police.DetectiveRoleImp;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Owns the status transitions that move an investigation between the hands of a detective and the
 * emergency reports queue.
 * <p>
 * These transitions are driven from two very different places: a detective clicking the emergency
 * dialog, and the inactivity sweep taking a case away from someone who sat on it. Keeping them here
 * means the crime scene, the emergency report and the progress sessions are always kept in step,
 * instead of each caller reimplementing half of the rule.
 * <p>
 * All methods mutate the investigation and therefore fire {@code InvestigationStatusChangeEvent}:
 * <strong>they must be called from the main server thread.</strong>
 */
public final class InvestigationLifecycleService {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<EmergencyManager> emergencyManager;
    private final @NotNull Supplier<DetectiveStepManager> detectiveStepManager;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
    private final @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper;
    private final @NotNull Supplier<MinigameManager> minigameManager;
    private final @NotNull Supplier<DetectiveNotificationService> detectiveNotificationService;
    private final @NotNull Supplier<InvestigationProgressManager> investigationProgressManager;

    public InvestigationLifecycleService(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<EmergencyManager> emergencyManager,
            @NotNull Supplier<DetectiveStepManager> detectiveStepManager, @NotNull Supplier<CrimeSceneManager> crimeSceneManager,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<MinigameManager> minigameManager,
            @NotNull Supplier<DetectiveNotificationService> detectiveNotificationService,
            @NotNull Supplier<InvestigationProgressManager> investigationProgressManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.emergencyManager = emergencyManager;
        this.detectiveStepManager = detectiveStepManager;
        this.crimeSceneManager = crimeSceneManager;
        this.investigationAccessHelper = investigationAccessHelper;
        this.minigameManager = minigameManager;
        this.detectiveNotificationService = detectiveNotificationService;
        this.investigationProgressManager = investigationProgressManager;
    }

    /**
     * Claims an unclaimed investigation for a detective: {@code REPORTED -> OPEN}.
     * <p>
     * The case is locked to its detective, the emergency report is withdrawn so that nobody else can
     * pick it from the reports menu, and a progress session is started so the inactivity clock begins
     * running.
     *
     * @param investigation the investigation being claimed
     * @param detectiveId   the detective claiming it
     * @return a future completing once the progress se.ssion exists
     */
    public @NotNull CompletableFuture<Void> claim(
            @NotNull Investigation<?, ?> investigation,
            @NotNull UUID detectiveId
    ) {
        Objects.requireNonNull(investigation, "investigation");
        Objects.requireNonNull(detectiveId, "detectiveId");

        if (!investigation.status().isClaimable()) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Investigation " + investigation.uniqueIdentifier() + " is not claimable (status: "
                            + investigation.status().name() + ")"
            ));
        }

        UUID investigationId = investigation.uniqueIdentifier();

        // Assign before the status flip so the case is never OPEN with nobody on it.
        investigation.assignDetective(new DetectiveRoleImp(detectiveId));
        investigation.setStatus(InvestigationStatus.OPEN);

        return emergencyManager.get()
                .removeReportsByInvestigation(investigationId)
                .thenCompose(_ -> startOrReuseSession(investigationId, detectiveId))
                .thenAccept(_ -> {
                    awardVisitIfAlreadyInScene(investigation, detectiveId);
                    notifyStepSystem(investigationId, detectiveId);
                });
    }

    /**
     * Tells the step system this detective just joined the case, so their action bar follows it -
     * "most recently joined" is exactly the claim order. Non-fatal on purpose: a claim must not
     * fail because a guidance system is not up yet.
     */
    private void notifyStepSystem(@NotNull UUID investigationId, @NotNull UUID detectiveId) {
        try {
            detectiveStepManager.get().notifyJoinedInvestigation(detectiveId, investigationId);
        } catch (IllegalStateException notReady) {
            // steps not initialized: the manager's own login resolution covers this detective later
        }
    }

    /**
     * Awards the crime scene visit when the new detective is already standing in the scene.
     * <p>
     * The visit is normally detected as a scene-entry transition, which never fires for someone who
     * claimed the case from inside it - they had to walk out and back in for it to count.
     */
    private void awardVisitIfAlreadyInScene(@NotNull Investigation<?, ?> investigation, @NotNull UUID detectiveId) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player detective = plugin.getServer().getPlayer(detectiveId);
            if (detective == null) {
                return;
            }

            crimeSceneManager.get().getScene(investigation)
                    .filter(scene -> scene.playersInScene().contains(detective))
                    .ifPresent(_ -> investigationAccessHelper.get()
                            .awardVisitCrimeScene(detective, investigation));
        });
    }

    /**
     * Hands an investigation back to the reports queue: {@code OPEN -> REPORTED}.
     * <p>
     * Every detective is dropped and their sessions are closed as
     * {@link InvestigationProgressManager.SessionStatus#TIMED_OUT}, then the emergency report is
     * re-issued so the case reappears in the reports menu for somebody else to take.
     * <p>
     * The case is reported, with nobody on it, when this returns. Closing the sessions and re-issuing
     * the report come after, and a failure there is logged here, once.
     *
     * @param investigation the investigation to release
     * @param reason        human-readable reason, used for logging and the detective notification
     */
    public void releaseToReported(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        Objects.requireNonNull(investigation, "investigation");
        Objects.requireNonNull(reason, "reason");

        if (investigation.status() != InvestigationStatus.OPEN) {
            return;
        }

        UUID investigationId = investigation.uniqueIdentifier();

        // A case going back to the pool takes its running search with it. A dropped detective's
        // minigame would otherwise keep ticking headless: its eventual timeout landed on whoever
        // claimed the case next - a fresh claim gone COLD seconds later for a search its new
        // detective never ran - and its teardown could stomp the blocks of their own search.
        minigameManager.get().allMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.investigation().equals(investigation))
                .filter(minigame -> minigame.state() == MinigameState.RUNNING
                        || minigame.state() == MinigameState.PAUSED)
                .forEach(MurderClueCaptureMinigame::cancel);

        List<UUID> droppedDetectives = investigation.detectives().stream()
                .map(PoliceRole::uniqueIdentifier)
                .toList();

        for (UUID detectiveId : droppedDetectives) {
            investigation.removeDetective(detectiveId);
        }

        investigation.setStatus(InvestigationStatus.REPORTED);

        // Notify after the transition so %investigation_status% resolves to the new state.
        for (UUID detectiveId : droppedDetectives) {
            detectiveNotificationService.get().notifyDroppedForInactivity(detectiveId, investigation, reason);
        }

        StyledLog.info(logger, "Lifecycle", "Investigation " + investigationId
                + " released back to REPORTED (" + reason + "), dropped " + droppedDetectives.size() + " detective(s).");

        // A detective can claim the case again while the sessions close; then it is no longer
        // reported, and neither a fresh report nor an "available" broadcast would be true.
        // Started inside the chain, so a throw while starting is logged like a failure later on.
        CompletableFuture.completedFuture(null)
                .thenCompose(_ -> closeSessions(investigationId, InvestigationProgressManager.SessionStatus.TIMED_OUT))
                .thenCompose(_ -> investigation.status() != InvestigationStatus.REPORTED
                        ? CompletableFuture.<Void>completedFuture(null)
                        : emergencyManager.get()
                                .reissueReport(investigationId, investigation.victim().uniqueIdentifier())
                                // The broadcast walks the online players, so it goes back to the main thread.
                                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                                    if (investigation.status() == InvestigationStatus.REPORTED) {
                                        detectiveNotificationService.get().broadcastInvestigationAvailable(investigation);
                                    }
                                })))
                .exceptionally(throwable -> {
                    StyledLog.error(logger, "Lifecycle", "Investigation " + investigationId
                            + " went back to REPORTED, but closing its sessions or re-issuing its report failed", throwable);
                    return null;
                });
    }

    /**
     * Closes a searched investigation as unsolved: {@code SEARCHED -> COLD}.
     * <p>
     * Reached when the crime scene has been searched but the detective never gathered enough progress
     * to close the case within the configured period. The tracked progress is discarded along with it.
     *
     * @param investigation the investigation going cold
     * @param reason        human-readable reason, used for logging
     * @return a future completing once the progress has been discarded
     */
    public @NotNull CompletableFuture<Void> markCold(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        Objects.requireNonNull(investigation, "investigation");
        Objects.requireNonNull(reason, "reason");

        if (investigation.status() != InvestigationStatus.SEARCHED) {
            return CompletableFuture.completedFuture(null);
        }

        return closeAsCold(investigation, reason);
    }

    /**
     * Closes an open investigation whose scene search was lost: {@code OPEN -> COLD}, without
     * pausing at {@code SEARCHED}. SEARCHED reads as progress - it completes the search step and
     * unlocks the evidence work - and a failed search is not progress: the case dies where it
     * stands.
     *
     * @param investigation the investigation whose search failed
     * @param reason        human-readable reason, used for logging
     * @return a future completing once the progress has been discarded
     */
    public @NotNull CompletableFuture<Void> failSearch(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        Objects.requireNonNull(investigation, "investigation");
        Objects.requireNonNull(reason, "reason");

        if (investigation.status() != InvestigationStatus.OPEN) {
            return CompletableFuture.completedFuture(null);
        }

        return closeAsCold(investigation, reason);
    }

    /** The one transition to COLD: set the status, notify, log, and discard the tracked progress. */
    private @NotNull CompletableFuture<Void> closeAsCold(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        UUID investigationId = investigation.uniqueIdentifier();

        List<UUID> detectivesOnCase = investigation.detectives().stream()
                .map(PoliceRole::uniqueIdentifier)
                .toList();

        investigation.setStatus(InvestigationStatus.COLD);

        // Notify after the transition so %investigation_status% resolves to the new state.
        for (UUID detectiveId : detectivesOnCase) {
            detectiveNotificationService.get().notifyInvestigationWentCold(detectiveId, investigation, reason);
        }

        StyledLog.info(logger, "Lifecycle", "Investigation " + investigationId + " went COLD (" + reason + ").");

        return investigationProgressManager.get()
                .deleteAllProgressForInvestigation(investigationId)
                .exceptionally(throwable -> {
                    StyledLog.error(logger, "Lifecycle",
                            "Failed to discard progress for cold investigation " + investigationId, throwable);
                    return null;
                });
    }

    private @NotNull CompletableFuture<InvestigationProgressSessionDto> startOrReuseSession(
            @NotNull UUID investigationId,
            @NotNull UUID detectiveId
    ) {
        InvestigationProgressManager progressManager = investigationProgressManager.get();
        return progressManager.getActiveSession(investigationId, detectiveId)
                .thenCompose(existing -> existing
                        .map(CompletableFuture::completedFuture)
                        .orElseGet(() -> progressManager.startSession(investigationId, detectiveId)));
    }

    private @NotNull CompletableFuture<Void> closeSessions(
            @NotNull UUID investigationId,
            @NotNull InvestigationProgressManager.SessionStatus finalStatus
    ) {
        InvestigationProgressManager progressManager = investigationProgressManager.get();
        return progressManager.listSessionsByInvestigation(investigationId)
                .thenCompose(sessions -> {
                    List<CompletableFuture<Void>> closures = new ArrayList<>();
                    for (InvestigationProgressSessionDto session : sessions) {
                        // Already terminal sessions are history; re-closing one would only move its end time.
                        if (isTerminal(session)) {
                            continue;
                        }
                        closures.add(progressManager.closeSession(session.sessionId(), finalStatus)
                                .exceptionally(throwable -> {
                                    StyledLog.warn(logger, "Lifecycle",
                                            "Failed to close progress session " + session.sessionId(), throwable);
                                    return null;
                                }));
                    }
                    return CompletableFuture.allOf(closures.toArray(new CompletableFuture<?>[0]));
                });
    }

    private static boolean isTerminal(@NotNull InvestigationProgressSessionDto session) {
        try {
            InvestigationProgressManager.SessionStatus status =
                    InvestigationProgressManager.SessionStatus.valueOf(session.status());
            return status == InvestigationProgressManager.SessionStatus.COMPLETED
                    || status == InvestigationProgressManager.SessionStatus.CANCELLED
                    || status == InvestigationProgressManager.SessionStatus.TIMED_OUT;
        } catch (IllegalArgumentException unknownStatus) {
            return false;
        }
    }
}