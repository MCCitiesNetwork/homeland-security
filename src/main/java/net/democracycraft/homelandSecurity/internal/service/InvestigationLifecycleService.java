package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.bukkit.entity.Player;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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

    private final @NotNull HomelandSecurity plugin;

    public InvestigationLifecycleService(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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

        if (!investigation.getStatus().isClaimable()) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Investigation " + investigation.getUniqueIdentifier() + " is not claimable (status: "
                            + investigation.getStatus().name() + ")"
            ));
        }

        UUID investigationId = investigation.getUniqueIdentifier();

        // Assign before the status flip so the case is never OPEN with nobody on it.
        investigation.assignDetective(new DetectiveRoleImp(detectiveId));
        investigation.setStatus(InvestigationStatus.OPEN);

        return plugin.getEmergencyManager()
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
            plugin.getDetectiveStepManager().notifyJoinedInvestigation(detectiveId, investigationId);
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

            plugin.getCrimeSceneManager().getScene(investigation)
                    .filter(scene -> scene.getPlayersInScene().contains(detective))
                    .ifPresent(_ -> plugin.getInvestigationAccessHelper()
                            .awardVisitCrimeScene(detective, investigation));
        });
    }

    /**
     * Hands an investigation back to the reports queue: {@code OPEN -> REPORTED}.
     * <p>
     * Every detective is dropped and their sessions are closed as
     * {@link InvestigationProgressManager.SessionStatus#TIMED_OUT}, then the emergency report is
     * re-issued so the case reappears in the reports menu for somebody else to take.
     *
     * @param investigation the investigation to release
     * @param reason        human-readable reason, used for logging and the detective notification
     * @return a future completing once the sessions are closed and the report is re-issued
     */
    public @NotNull CompletableFuture<Void> releaseToReported(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        Objects.requireNonNull(investigation, "investigation");
        Objects.requireNonNull(reason, "reason");

        if (investigation.getStatus() != InvestigationStatus.OPEN) {
            return CompletableFuture.completedFuture(null);
        }

        UUID investigationId = investigation.getUniqueIdentifier();

        // A case going back to the pool takes its running search with it. A dropped detective's
        // minigame would otherwise keep ticking headless: its eventual timeout landed on whoever
        // claimed the case next - a fresh claim gone COLD seconds later for a search its new
        // detective never ran - and its teardown could stomp the blocks of their own search.
        plugin.getMinigameManager().getAllMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.getInvestigation().equals(investigation))
                .filter(minigame -> minigame.getState() == MinigameState.RUNNING
                        || minigame.getState() == MinigameState.PAUSED)
                .forEach(MurderClueCaptureMinigame::cancel);

        List<UUID> droppedDetectives = investigation.getDetectives().stream()
                .map(PoliceRole::getUniqueIdentifier)
                .toList();

        for (UUID detectiveId : droppedDetectives) {
            investigation.removeDetective(detectiveId);
        }

        investigation.setStatus(InvestigationStatus.REPORTED);

        // Notify after the transition so %investigation_status% resolves to the new state.
        for (UUID detectiveId : droppedDetectives) {
            plugin.getDetectiveNotificationService().notifyDroppedForInactivity(detectiveId, investigation, reason);
        }

        StyledLog.info(plugin.getComponentLogger(), lifecycleLog("Investigation " + investigationId
                + " released back to REPORTED (" + reason + "), dropped " + droppedDetectives.size() + " detective(s).", NamedTextColor.GRAY));

        // A detective can claim the case again while the sessions close; then it is no longer
        // reported, and neither a fresh report nor an "available" broadcast would be true.
        return closeSessions(investigationId, InvestigationProgressManager.SessionStatus.TIMED_OUT)
                .thenCompose(_ -> investigation.getStatus() != InvestigationStatus.REPORTED
                        ? CompletableFuture.<Void>completedFuture(null)
                        : plugin.getEmergencyManager()
                                .reissueReport(investigationId, investigation.getVictim().getUniqueIdentifier())
                                // The broadcast walks the online players, so it goes back to the main thread.
                                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                                    if (investigation.getStatus() == InvestigationStatus.REPORTED) {
                                        plugin.getDetectiveNotificationService().broadcastInvestigationAvailable(investigation);
                                    }
                                })))
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), lifecycleLog("Failed to release investigation " + investigationId + " back to REPORTED: " + throwable.getMessage(), NamedTextColor.RED));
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

        if (investigation.getStatus() != InvestigationStatus.SEARCHED) {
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

        if (investigation.getStatus() != InvestigationStatus.OPEN) {
            return CompletableFuture.completedFuture(null);
        }

        return closeAsCold(investigation, reason);
    }

    /** The one transition to COLD: set the status, notify, log, and discard the tracked progress. */
    private @NotNull CompletableFuture<Void> closeAsCold(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String reason
    ) {
        UUID investigationId = investigation.getUniqueIdentifier();

        List<UUID> detectivesOnCase = investigation.getDetectives().stream()
                .map(PoliceRole::getUniqueIdentifier)
                .toList();

        investigation.setStatus(InvestigationStatus.COLD);

        // Notify after the transition so %investigation_status% resolves to the new state.
        for (UUID detectiveId : detectivesOnCase) {
            plugin.getDetectiveNotificationService().notifyInvestigationWentCold(detectiveId, investigation, reason);
        }

        StyledLog.info(plugin.getComponentLogger(), lifecycleLog("Investigation " + investigationId + " went COLD (" + reason + ").", NamedTextColor.GRAY));

        return plugin.getInvestigationProgressManager()
                .deleteAllProgressForInvestigation(investigationId)
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), lifecycleLog("Failed to discard progress for cold investigation " + investigationId + ": " + throwable.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    private @NotNull CompletableFuture<InvestigationProgressSessionDto> startOrReuseSession(
            @NotNull UUID investigationId,
            @NotNull UUID detectiveId
    ) {
        InvestigationProgressManager progressManager = plugin.getInvestigationProgressManager();
        return progressManager.getActiveSession(investigationId, detectiveId)
                .thenCompose(existing -> existing
                        .map(CompletableFuture::completedFuture)
                        .orElseGet(() -> progressManager.startSession(investigationId, detectiveId)));
    }

    private @NotNull CompletableFuture<Void> closeSessions(
            @NotNull UUID investigationId,
            @NotNull InvestigationProgressManager.SessionStatus finalStatus
    ) {
        InvestigationProgressManager progressManager = plugin.getInvestigationProgressManager();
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
                                    StyledLog.warn(plugin.getComponentLogger(), lifecycleLog("Failed to close progress session " + session.sessionId() + ": " + throwable.getMessage(), NamedTextColor.GRAY));
                                    return null;
                                }));
                    }
                    return CompletableFuture.allOf(closures.toArray(new CompletableFuture<?>[0]));
                });
    }

    /**
     * Builds a lifecycle-prefixed log line.
     */
    private static @NotNull Component lifecycleLog(@NotNull String message, @NotNull NamedTextColor color) {
        return Component.text()
                .append(Component.text("[Lifecycle] ", NamedTextColor.GOLD))
                .append(Component.text(message, color))
                .build();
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