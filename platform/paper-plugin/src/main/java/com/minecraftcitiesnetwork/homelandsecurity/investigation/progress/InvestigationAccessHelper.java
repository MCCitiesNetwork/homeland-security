package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.DetectiveUnlockedSectionEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationSection;

/**
 * Helper class for managing investigation access and progress.
 * <p>
 * All progress-related lookups/mutations are asynchronous (backed by
 * {@link InvestigationProgressManager}) and must not be blocked on with
 * {@code .join()} — callers on the main thread would stall the server if the
 * backing repository ever performs real I/O instead of resolving in-memory.
 */
public record InvestigationAccessHelper(
        @NotNull Plugin plugin,
        @NotNull Supplier<InvestigationProgressSettings> progressConfig,
        @NotNull Supplier<CrimeSceneManager> crimeSceneManager,
        @NotNull Supplier<InvestigationProgressManager> progressManager,
        @NotNull Supplier<DetectiveNotificationService> detectiveNotificationService
) {

    /**
     * Progress sessions that have collected the crime scene visit award. Keyed by session, the
     * thing that holds the points: a detective who claims a case again starts a new session from
     * zero and can earn the visit again, and one whose session is still running cannot. Keyed by
     * case and player, it outlived the points it guarded, and a full second search could end on 99
     * of the 100 the case needed.
     */
    private static final @NotNull Set<UUID> visitedSessions = ConcurrentHashMap.newKeySet();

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
        int requiredProgress = progressConfig.get().getRequiredProgress(section);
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
        return progressManager.get()
                .getPoints(investigation.uniqueIdentifier(), player.getUniqueId())
                .exceptionally(_ -> investigation.getDetectiveProgress(player.getUniqueId()));
    }

    /**
     * Sets the progress of a player on an investigation.
     */
    public @NotNull CompletableFuture<Integer> setProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int progress) {
        int sanitized = Math.max(0, progress);
        int oldProgress = investigation.getDetectiveProgress(player.getUniqueId());
        return progressManager.get()
                .setPoints(investigation.uniqueIdentifier(), player.getUniqueId(), sanitized)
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

    private @NotNull CompletableFuture<Integer> incrementProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int amount,
            @NotNull String reason) {
        // The audit reason is a machine key; the notification shows a readable one.
        String displayReason = switch (reason) {
            case "visit_crime_scene" -> "Visited the crime scene";
            case "brush_clue" -> "Brushed a clue";
            case "analyze_evidence" -> "Analyzed evidence";
            default -> "Progress adjusted";
        };
        UUID playerId = player.getUniqueId();
        int oldProgress = investigation.getDetectiveProgress(playerId);
        return progressManager.get()
                .addPoints(investigation.uniqueIdentifier(), playerId, amount, reason)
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
        if (investigation.status().isClosed()) {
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
        boolean visited = progressManager.get()
                .getActiveSession(investigation.uniqueIdentifier(), player.getUniqueId())
                .getNow(Optional.empty())
                .map(session -> visitedSessions.contains(session.sessionId()))
                .orElse(false);
        if (visited) {
            return true;
        }
        return crimeSceneManager.get().getScene(investigation)
                .map(scene -> scene.playersInScene().contains(player))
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
        return progressManager.get()
                .startSession(investigation.uniqueIdentifier(), player.getUniqueId())
                .thenCompose(session -> {
                    if (!visitedSessions.add(session.sessionId())) {
                        return getProgress(player, investigation);
                    }
                    return incrementProgress(player, investigation,
                            progressConfig.get().awardVisitCrimeScene(), "visit_crime_scene");
                });
    }

    /**
     * Awards progress for brushing a clue from the crime scene.
     * <p>
     * Idempotent by {@code clue}'s UUID within the detective's session via
     * {@link InvestigationProgressManager#addClues} — brushing the same clue twice in one claim only
     * awards points once. A new claim of the same case is a new session and pays again.
     */
    public @NotNull CompletableFuture<Integer> awardBrushClue(@NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull Clue<?> clue) {
        return awardBrushClues(player, investigation, List.of(clue));
    }

    /**
     * {@link #awardBrushClue} for several clues at once, saved in one write and told to the
     * detective as one award: the search counts the corpse, and every clue brushed out in an earlier
     * search, as it starts.
     */
    public @NotNull CompletableFuture<Integer> awardBrushClues(
            @NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull Collection<? extends Clue<?>> clues) {
        if (checkProgressEligibility(player, investigation) != ProgressEligibility.ALLOWED) {
            return getProgress(player, investigation);
        }

        UUID investigationId = investigation.uniqueIdentifier();
        UUID playerId = player.getUniqueId();
        int award = progressConfig.get().calculateClueBrushAward(investigation.clues().size());
        int oldProgress = investigation.getDetectiveProgress(playerId);
        Set<UUID> clueIds = clues.stream().map(Clue::uniqueIdentifier).collect(Collectors.toSet());

        return progressManager.get()
                .addClues(investigationId, playerId, clueIds, award, "brush_clue")
                .exceptionally(_ -> {
                    int currentProgress = investigation.getDetectiveProgress(playerId);
                    int newProgress = Math.max(0, currentProgress + award * clueIds.size());
                    investigation.setDetectiveProgress(playerId, newProgress);
                    return newProgress;
                })
                .thenApply(newProgress -> onProgressChanged(player, investigation, oldProgress, newProgress, "Brushed a clue"));
    }

    /**
     * Takes back brushed clues whose items are gone: taken back by a search that was lost or called
     * off, or destroyed in the world. They are no longer brushed, so a search begun again buries
     * them, and the share {@link #awardBrushClue} paid for each in this claim is taken off again, so
     * brushing one once more pays it once more and no more. The detective may be offline. A case
     * whose progress is gone, as a cold one's is, has nothing taken back, so a take-back may come after it.
     * <p>
     * A case whose search was won takes nothing back. It can never be searched again, so a take-back
     * there only took points off, and a detective who lost a clue item after the win could fall
     * below a section they had already opened.
     *
     * @param playerId the detective who brushed them out
     * @param clueIds  the clues whose items are gone
     * @return the detective's progress afterwards
     */
    public @NotNull CompletableFuture<Integer> revokeBrushClues(
            @NotNull UUID playerId, @NotNull Investigation<?, ?> investigation, @NotNull Set<UUID> clueIds) {
        if (isSearchWon(investigation.status())) {
            return CompletableFuture.completedFuture(investigation.getDetectiveProgress(playerId));
        }
        UUID investigationId = investigation.uniqueIdentifier();
        int award = progressConfig.get().calculateClueBrushAward(investigation.clues().size());
        return progressManager.get()
                .takeBackClues(investigationId, playerId, clueIds, award, "clue_taken_back")
                .thenApply(_ -> investigation.getDetectiveProgress(playerId));
    }

    /**
     * Whether a case in this status had its search won: searched, or solved after it. Nothing a
     * search brushed out is taken back from such a case.
     */
    public static boolean isSearchWon(@NotNull InvestigationStatus status) {
        return status == InvestigationStatus.SEARCHED || status == InvestigationStatus.SOLVED;
    }

    /**
     * Awards progress for analyzing one clue with the investigation scanner.
     * <p>
     * Idempotent by {@code clue}'s UUID via {@link InvestigationProgressManager#addScannedClue(UUID, UUID, UUID, int, String)} —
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

        UUID investigationId = investigation.uniqueIdentifier();
        UUID playerId = player.getUniqueId();
        int scannableClues = investigation.clueManager().getCluesByType(ItemClue.class).size();
        int award = progressConfig.get().calculateAnalyzeEvidenceAward(scannableClues);
        int oldProgress = investigation.getDetectiveProgress(playerId);

        return progressManager.get()
                .addScannedClue(investigationId, playerId, clue.uniqueIdentifier(), award, "analyze_evidence")
                .thenCompose(paid -> paid.isPresent()
                        ? CompletableFuture.completedFuture(
                                new EvidenceAnalysis(ProgressEligibility.ALLOWED, true, award, paid.getAsInt()))
                        : progressManager.get().getPoints(investigationId, playerId)
                                .thenApply(progress -> new EvidenceAnalysis(ProgressEligibility.ALLOWED, false, 0, progress)))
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

    public @NotNull InvestigationProgressSettings config() {
        return progressConfig.get();
    }

    public int getRequiredProgress(@NotNull InvestigationSection section) {
        return progressConfig.get().getRequiredProgress(section);
    }

    /**
     * Calculates the percentage of progress towards a section.
     */
    public @NotNull CompletableFuture<Integer> getProgressPercentage(@NotNull Player player, @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationSection section) {
        int required = progressConfig.get().getRequiredProgress(section);
        if (required <= 0) {
            return CompletableFuture.completedFuture(100);
        }
        return getProgress(player, investigation)
                .thenApply(current -> Math.min(100, (current * 100) / required));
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
                    detectiveNotificationService.get()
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

        InvestigationProgressSettings settings = progressConfig.get();

        List<InvestigationSection> unlockedSections = new ArrayList<>();
        for (InvestigationSection section : InvestigationSection.values()) {
            int required = settings.getRequiredProgress(section);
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
            detectiveNotificationService.get()
                    .notifySectionsUnlocked(player.getUniqueId(), investigation, unlockedSections, newProgress);
        });

        return newProgress;
    }
}