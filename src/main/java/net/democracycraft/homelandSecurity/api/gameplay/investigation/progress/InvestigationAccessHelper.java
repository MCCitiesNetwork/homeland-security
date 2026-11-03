package net.democracycraft.homelandSecurity.api.gameplay.investigation.progress;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.progress.DetectiveUnlockedSectionEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Helper class for managing investigation access and progress.
 * <p>
 * All progress-related lookups/mutations are asynchronous (backed by
 * {@link InvestigationProgressManager}) and must not be blocked on with
 * {@code .join()} — callers on the main thread would stall the server if the
 * backing repository ever performs real I/O instead of resolving in-memory.
 */
public record InvestigationAccessHelper(@NotNull HomelandSecurity plugin) {

    /**
     * Progress sessions that have collected the crime scene visit award. Keyed by session, the
     * thing that holds the points: a detective who claims a case again starts a new session from
     * zero and can earn the visit again, and one whose session is still running cannot. Keyed by
     * case and player, it outlived the points it guarded, and a full second search could end on 99
     * of the 100 the case needed.
     */
    private static final Set<UUID> visitedSessions = ConcurrentHashMap.newKeySet();

    /**
     * Checks if a player can access an investigation at all.
     */
    public boolean canAccess(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player)) {
            return true;
        }
        return investigation.isDetective(player.getUniqueId());
    }

    /**
     * Checks if a player can view a specific section of an investigation.
     * <p>
     * Reads the investigation's cached progress field directly (no async call needed —
     * this value is kept in sync by {@link InvestigationProgressManager} on every mutation).
     */
    public boolean canViewSection(
            @NotNull Player player,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationSection section
    ) {
        if (HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player)) {
            return true;
        }
        if (!investigation.isDetective(player.getUniqueId())) {
            return false;
        }
        int playerProgress = investigation.getDetectiveProgress(player.getUniqueId());
        int requiredProgress = plugin.getInvestigationProgressConfig().getRequiredProgress(section);
        return playerProgress >= requiredProgress;
    }

    public boolean hasMinimumProgress(
            @NotNull Player player,
            @NotNull Investigation<?, ?> investigation,
            int requiredProgress
    ) {
        if (HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player)) {
            return true;
        }
        if (!investigation.isDetective(player.getUniqueId())) {
            return false;
        }
        return investigation.getDetectiveProgress(player.getUniqueId()) >= requiredProgress;
    }

    /**
     * Gets the current progress of a player on an investigation.
     * Falls back to the investigation's cached value if the progress manager fails.
     */
    public @NotNull CompletableFuture<Integer> getProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return progressManager()
                .getPoints(investigation.getUniqueIdentifier(), player.getUniqueId())
                .exceptionally(_ -> investigation.getDetectiveProgress(player.getUniqueId()));
    }

    /**
     * Sets the progress of a player on an investigation.
     */
    public @NotNull CompletableFuture<Integer> setProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int progress) {
        int sanitized = Math.max(0, progress);
        int oldProgress = investigation.getDetectiveProgress(player.getUniqueId());
        return progressManager()
                .setPoints(investigation.getUniqueIdentifier(), player.getUniqueId(), sanitized)
                .exceptionally(_ -> {
                    investigation.setDetectiveProgress(player.getUniqueId(), sanitized);
                    return sanitized;
                })
                .thenApply(newProgress -> onProgressChanged(player, investigation, oldProgress, newProgress, "Progress adjusted"));
    }

    /**
     * Increments the progress of a player on an investigation.
     */
    public @NotNull CompletableFuture<Integer> incrementProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int amount) {
        return incrementProgress(player, investigation, amount, "manual_increment");
    }

    private @NotNull CompletableFuture<Integer> incrementProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int amount, @NotNull String reason) {
        // The audit reason is a machine key; the notification shows a readable one.
        String displayReason = switch (reason) {
            case "visit_crime_scene" -> "Visited the crime scene";
            case "brush_clue" -> "Brushed a clue";
            case "analyze_evidence" -> "Analyzed evidence";
            default -> "Progress adjusted";
        };
        UUID playerId = player.getUniqueId();
        int oldProgress = investigation.getDetectiveProgress(playerId);
        return progressManager()
                .addPoints(investigation.getUniqueIdentifier(), playerId, amount, reason)
                .exceptionally(_ -> {
                    int currentProgress = investigation.getDetectiveProgress(playerId);
                    int newProgress = Math.max(0, currentProgress + amount);
                    investigation.setDetectiveProgress(playerId, newProgress);
                    return newProgress;
                })
                .thenApply(newProgress -> onProgressChanged(player, investigation, oldProgress, newProgress, displayReason));
    }

    /**
     * Whether a player may earn progress on an investigation right now, and why not when they may
     * not.
     * <p>
     * One rule for every award: progress is something a case's own detectives earn while the case is
     * still live. It deliberately does not honour
     * {@link HomelandSecurityPermission#INVESTIGATION_OVERRIDE} — that permission opens the menus for
     * staff to look at a case, not to collect points on it.
     *
     * @param player        the player trying to earn progress
     * @param investigation the investigation they would earn it on
     * @return whether the award may happen, and the reason when it may not
     */
    public @NotNull ProgressEligibility checkProgressEligibility(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (investigation.getStatus().isClosed()) {
            return ProgressEligibility.CASE_CLOSED;
        }
        if (!investigation.isDetective(player.getUniqueId())) {
            return ProgressEligibility.NOT_A_DETECTIVE;
        }
        return ProgressEligibility.ALLOWED;
    }

    /**
     * Why a player may not earn progress on an investigation.
     */
    public enum ProgressEligibility {
        /** They may. */
        ALLOWED,
        /** The case is over: nothing from it is worth points any more. */
        CASE_CLOSED,
        /** They are not one of the case's detectives. */
        NOT_A_DETECTIVE
    }

    /**
     * Whether this detective has been to the investigation's crime scene: they collected the visit
     * award, or they are standing in the scene right now.
     * <p>
     * Backed by the same in-memory guard as the award, so it shares its restart caveat: after a
     * restart the answer is no until they set foot in the scene again. Synchronous on purpose - the
     * step system reads it on a tick - so it takes the session only if the lookup has already
     * answered, which the in-memory progress manager always has.
     *
     * @param player        the detective
     * @param investigation the investigation whose scene is asked about
     * @return true when they have visited the scene this session
     */
    public boolean hasVisitedCrimeScene(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        boolean visited = progressManager()
                .getActiveSession(investigation.getUniqueIdentifier(), player.getUniqueId())
                .getNow(Optional.empty())
                .map(session -> visitedSessions.contains(session.sessionId()))
                .orElse(false);
        if (visited) {
            return true;
        }
        return plugin.getCrimeSceneManager().getScene(investigation)
                .map(scene -> scene.getPlayersInScene().contains(player))
                .orElse(false);
    }

    /**
     * Awards progress for visiting the crime scene, once per progress session.
     * <p>
     * The guard is in-memory: after a restart the award could fire once more for a detective who
     * already collected it. Accepted trade-off (one small award) over persisting a marker.
     */
    public @NotNull CompletableFuture<Integer> awardVisitCrimeScene(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        // Checked before the once-only guard is consumed, so a refused visit does not burn the award
        // for the detective who later becomes entitled to it.
        if (checkProgressEligibility(player, investigation) != ProgressEligibility.ALLOWED) {
            return getProgress(player, investigation);
        }
        // startSession hands back the running session when there is one, and starts the one the
        // award would otherwise start, so the guard and the points always name the same session.
        return progressManager()
                .startSession(investigation.getUniqueIdentifier(), player.getUniqueId())
                .thenCompose(session -> {
                    if (!visitedSessions.add(session.sessionId())) {
                        return getProgress(player, investigation);
                    }
                    return incrementProgress(player, investigation,
                            plugin.getInvestigationProgressConfig().awardVisitCrimeScene(), "visit_crime_scene");
                });
    }

    /**
     * Awards progress for brushing a clue from the crime scene.
     * <p>
     * Idempotent by {@code clue}'s UUID within the detective's session via
     * {@link InvestigationProgressManager#addClue} — brushing the same clue twice in one claim only
     * awards points once. A new claim of the same case is a new session and pays again.
     */
    public @NotNull CompletableFuture<Integer> awardBrushClue(@NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull Clue<?> clue) {
        if (checkProgressEligibility(player, investigation) != ProgressEligibility.ALLOWED) {
            return getProgress(player, investigation);
        }

        UUID investigationId = investigation.getUniqueIdentifier();
        UUID playerId = player.getUniqueId();
        int totalClues = investigation.getClues().size();
        int award = plugin.getInvestigationProgressConfig().calculateClueBrushAward(totalClues);
        int oldProgress = investigation.getDetectiveProgress(playerId);

        return progressManager()
                .addClue(investigationId, playerId, clue.getUniqueIdentifier())
                .thenCompose(wasFirstTime -> {
                    if (!wasFirstTime) {
                        return progressManager().getPoints(investigationId, playerId);
                    }
                    return progressManager().addPoints(investigationId, playerId, award, "brush_clue");
                })
                .exceptionally(_ -> {
                    int currentProgress = investigation.getDetectiveProgress(playerId);
                    int newProgress = Math.max(0, currentProgress + award);
                    investigation.setDetectiveProgress(playerId, newProgress);
                    return newProgress;
                })
                .thenApply(newProgress -> onProgressChanged(player, investigation, oldProgress, newProgress, "Brushed a clue"));
    }

    /**
     * Awards progress for analyzing one clue with the investigation scanner.
     * <p>
     * Idempotent by {@code clue}'s UUID via {@link InvestigationProgressManager#addScannedClue} —
     * scanning the same clue twice only awards points once. Scanning is tracked apart from brushing:
     * picking a clue up at the scene does not analyze it.
     * <p>
     * The configured value is the total for analyzing every clue, so each scan pays its share and a
     * case with few clues is worth as much as a crowded one, exactly like the brushing award.
     * <p>
     * Refuses outright when the player is not entitled to progress on the case, and refuses without
     * recording the scan, so nothing about a closed or foreign case is consumed by the attempt. This
     * matters most for a closed case: its sessions are deleted on closure, so evidence still in an
     * inventory would otherwise read as never-scanned and pay out all over again.
     *
     * @param player        the detective scanning
     * @param investigation the investigation the clue belongs to
     * @param clue          the clue being analyzed
     * @return what the scan paid and the progress it left the detective on, or why it was refused
     */
    public @NotNull CompletableFuture<EvidenceAnalysis> awardAnalyzeEvidence(
            @NotNull Player player,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Clue<?> clue
    ) {
        ProgressEligibility eligibility = checkProgressEligibility(player, investigation);
        if (eligibility != ProgressEligibility.ALLOWED) {
            return getProgress(player, investigation)
                    .thenApply(progress -> new EvidenceAnalysis(eligibility, false, 0, progress));
        }

        UUID investigationId = investigation.getUniqueIdentifier();
        UUID playerId = player.getUniqueId();
        int scannableClues = investigation.getClueManager().getCluesByType(ItemClue.class).size();
        int award = plugin.getInvestigationProgressConfig().calculateAnalyzeEvidenceAward(scannableClues);
        int oldProgress = investigation.getDetectiveProgress(playerId);

        return progressManager()
                .addScannedClue(investigationId, playerId, clue.getUniqueIdentifier())
                .thenCompose(wasFirstTime -> {
                    if (!wasFirstTime) {
                        return progressManager().getPoints(investigationId, playerId)
                                .thenApply(progress -> new EvidenceAnalysis(ProgressEligibility.ALLOWED, false, 0, progress));
                    }
                    return progressManager().addPoints(investigationId, playerId, award, "analyze_evidence")
                            .thenApply(progress -> new EvidenceAnalysis(ProgressEligibility.ALLOWED, true, award, progress));
                })
                .exceptionally(_ -> {
                    int currentProgress = investigation.getDetectiveProgress(playerId);
                    int newProgress = Math.max(0, currentProgress + award);
                    investigation.setDetectiveProgress(playerId, newProgress);
                    return new EvidenceAnalysis(ProgressEligibility.ALLOWED, true, award, newProgress);
                })
                .thenApply(analysis -> new EvidenceAnalysis(
                        analysis.eligibility(),
                        analysis.firstScan(),
                        analysis.award(),
                        onProgressChanged(player, investigation, oldProgress, analysis.progress(), "Analyzed evidence")));
    }

    /**
     * Outcome of analyzing one clue.
     *
     * @param eligibility whether the scan was allowed at all; anything but
     *                    {@link ProgressEligibility#ALLOWED} means nothing was recorded or paid
     * @param firstScan   whether this was the first scan of that clue, and therefore the one that paid
     * @param award       the points paid, zero when the clue had already been analyzed or the scan was refused
     * @param progress    the detective's progress on the investigation afterwards
     */
    public record EvidenceAnalysis(@NotNull ProgressEligibility eligibility, boolean firstScan, int award, int progress) {

        /**
         * @return whether the scan was allowed to happen
         */
        public boolean isAllowed() {
            return eligibility == ProgressEligibility.ALLOWED;
        }
    }

    public boolean canViewBasicInfo(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.BASIC_INFO);
    }

    public boolean canViewClues(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.CLUES);
    }

    public boolean canViewSuspects(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.SUSPECTS);
    }

    public boolean canViewVictimDetails(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.VICTIM_DETAILS);
    }

    public boolean canAccessCrimeScene(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.CRIME_SCENE);
    }

    public boolean canViewFightDetails(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.FIGHT_DETAILS);
    }

    public boolean canSolveCase(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.SOLVE_CASE);
    }

    public @NotNull InvestigationProgressConfig config() {
        return plugin.getInvestigationProgressConfig();
    }

    public int getRequiredProgress(@NotNull InvestigationSection section) {
        return plugin.getInvestigationProgressConfig().getRequiredProgress(section);
    }

    /**
     * Calculates the percentage of progress towards a section.
     */
    public @NotNull CompletableFuture<Integer> getProgressPercentage(@NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull InvestigationSection section) {
        int required = plugin.getInvestigationProgressConfig().getRequiredProgress(section);
        if (required <= 0) {
            return CompletableFuture.completedFuture(100);
        }
        return getProgress(player, investigation)
                .thenApply(current -> Math.min(100, (current * 100) / required));
    }

    private @NotNull InvestigationProgressManager progressManager() {
        return plugin.getInvestigationProgressManager();
    }

    /**
     * Single tail for every award chain: notifies the detective of the points they just earned and
     * fires the section unlocks the change crossed. Returns {@code newProgress} unchanged so it can
     * sit at the end of a mutation chain.
     *
     * @param displayReason player-facing description of what earned the points
     */
    private int onProgressChanged(
            @NotNull Player player,
            @NotNull Investigation<?, ?> investigation,
            int oldProgress,
            int newProgress,
            @NotNull String displayReason
    ) {
        int gained = newProgress - oldProgress;
        if (gained > 0) {
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    plugin.getDetectiveNotificationService()
                            .notifyProgressAwarded(player.getUniqueId(), investigation, gained, newProgress, displayReason));
        }

        return fireSectionUnlocks(player, investigation, oldProgress, newProgress);
    }

    /**
     * Fires a {@link DetectiveUnlockedSectionEvent} for every section whose threshold was crossed by
     * a progress change, then passes the new progress through unchanged so this can sit at the end
     * of a mutation chain.
     * <p>
     * Sections with a zero threshold are available from the start and never fire. Events are
     * dispatched on the main thread, since progress mutations may complete inside async chains.
     *
     * @param player        the detective whose progress changed
     * @param investigation the investigation the progress belongs to
     * @param oldProgress   the detective's progress before the change
     * @param newProgress   the detective's progress after the change
     * @return {@code newProgress}, unchanged
     */
    private int fireSectionUnlocks(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int oldProgress, int newProgress) {
        if (newProgress <= oldProgress) {
            return newProgress;
        }

        InvestigationProgressConfig progressConfig = plugin.getInvestigationProgressConfig();

        List<InvestigationSection> unlockedSections = new ArrayList<>();
        for (InvestigationSection section : InvestigationSection.values()) {
            int required = progressConfig.getRequiredProgress(section);
            if (oldProgress < required && newProgress >= required) {
                unlockedSections.add(section);
            }
        }

        if (unlockedSections.isEmpty()) {
            return newProgress;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (InvestigationSection section : unlockedSections) {
                new DetectiveUnlockedSectionEvent(player, investigation, section, newProgress).callEvent();
            }

            // Told once, here, rather than once per event from a listener. The event stays
            // per-section because that is what a listener wants to react to; a detective does not
            // want three lines in a row saying the same award opened three things.
            plugin.getDetectiveNotificationService()
                    .notifySectionsUnlocked(player.getUniqueId(), investigation, unlockedSections, newProgress);
        });

        return newProgress;
    }
}