package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressSettings;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;

/**
 * Takes investigations away from detectives who have held them for too long.
 * <p>
 * Deliberately not a scheduled task. The evaluator is driven by the {@code InvestigationManager}
 * lookups that already happen constantly while the server is being played — opening a menu, completing
 * a command, resolving a tool target — and is throttled so that at most one sweep runs per configured
 * interval. When nobody is interacting with the plugin there is nothing to demote anyway.
 * <p>
 * Both rules measure elapsed time since the case was last worked on: every award, brushed clue and
 * scanned clue bumps the session's {@link InvestigationProgressSessionDto#updatedAt()}, so an
 * actively played case keeps refreshing its clock, and a claimed case that nobody touches measures
 * from its {@link InvestigationProgressSessionDto#startedAt()}:
 * <ul>
 *   <li>{@link InvestigationStatus#OPEN} past the configured period is released back to
 *       {@link InvestigationStatus#REPORTED} and the detective is dropped.</li>
 *   <li>{@link InvestigationStatus#SEARCHED} past its (longer) period goes
 *       {@link InvestigationStatus#COLD}: the scene was searched but never enough progress was
 *       gathered to close the case.</li>
 * </ul>
 */
public final class DetectiveInactivityEvaluator {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<InvestigationProgressManager> investigationProgressManager;
    private final @NotNull Supplier<InvestigationLifecycleService> investigationLifecycleService;
    private final @NotNull Supplier<InvestigationProgressSettings> investigationProgressConfig;
    private final @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig;

    /**
     * Supplies a snapshot of the managed investigations without going back through the manager's
     * public lookups, which would re-enter this evaluator.
     */
    private final @NotNull Supplier<Collection<Investigation<?, ?>>> investigationSupplier;

    /**
     * Fallback clock for investigations that have no progress session at all, which happens when a
     * detective was attached by an admin command rather than through the emergency dialog. The clock
     * starts the first time the evaluator sees the case rather than at the epoch, so a missing session
     * can never cause an instant demotion.
     */
    private final @NotNull Map<UUID, Long> firstSeenAt = new ConcurrentHashMap<>();

    private final @NotNull AtomicLong lastEvaluationAt = new AtomicLong(0L);
    private final @NotNull AtomicBoolean evaluating = new AtomicBoolean(false);
    private volatile boolean armed = false;

    public DetectiveInactivityEvaluator(
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationLifecycleService> investigationLifecycleService,
            @NotNull Supplier<InvestigationProgressSettings> investigationProgressConfig,
            @NotNull Supplier<DetectiveNotificationSettings> detectiveNotificationConfig,
            @NotNull Supplier<Collection<Investigation<?, ?>>> investigationSupplier
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.investigationProgressManager = investigationProgressManager;
        this.investigationLifecycleService = investigationLifecycleService;
        this.investigationProgressConfig = investigationProgressConfig;
        this.detectiveNotificationConfig = detectiveNotificationConfig;
        this.investigationSupplier = Objects.requireNonNull(investigationSupplier, "investigationSupplier");
    }

    /**
     * Enables evaluation. Called once the startup chain has finished loading configs, investigations
     * and progress sessions; until then a sweep would read half-initialized state and could demote
     * cases whose sessions simply had not been restored yet.
     */
    public void arm() {
        this.armed = true;
    }

    /**
     * Forgets the fallback clock of an investigation that is no longer managed.
     *
     * @param investigationUniqueIdentifier the investigation to forget
     */
    public void forget(@NotNull UUID investigationUniqueIdentifier) {
        firstSeenAt.remove(investigationUniqueIdentifier);
    }

    /**
     * Runs a sweep if one is due.
     * <p>
     * Safe to call from any thread and from any frequency: the throttle keeps at most one sweep per
     * configured interval and the reentrancy guard stops a sweep from triggering itself through the
     * status change it performs.
     */
    public void maybeEvaluate() {
        if (!armed) {
            return;
        }

        Optional<InvestigationProgressSettings> loaded = progressConfig();
        if (loaded.isEmpty()) {
            return;
        }
        InvestigationProgressSettings config = loaded.orElseThrow();

        if (!config.isOpenInactivityEnabled() && !config.isSearchedInactivityEnabled()) {
            return;
        }

        long now = System.currentTimeMillis();
        long previous = lastEvaluationAt.get();
        if (now - previous < config.inactivityCheckIntervalMillis()) {
            return;
        }
        if (!lastEvaluationAt.compareAndSet(previous, now)) {
            // Another caller claimed this slot.
            return;
        }

        // Demoting fires a status change event, which reaches listeners that look investigations up
        // again; without this guard the sweep would recurse into itself.
        if (!evaluating.compareAndSet(false, true)) {
            return;
        }

        try {
            evaluate(config, now);
        } catch (Exception exception) {
            StyledLog.warn(logger, "Inactivity", "Sweep failed", exception);
        } finally {
            evaluating.set(false);
        }
    }

    private void evaluate(@NotNull InvestigationProgressSettings config, long now) {
        for (Investigation<?, ?> investigation : investigationSupplier.get()) {
            InvestigationStatus status = investigation.status();

            boolean openRule = status == InvestigationStatus.OPEN && config.isOpenInactivityEnabled();
            boolean searchedRule = status == InvestigationStatus.SEARCHED && config.isSearchedInactivityEnabled();

            if (!openRule && !searchedRule) {
                continue;
            }

            long threshold = openRule
                    ? config.inactiveOpenDetectiveTimeMillis()
                    : config.inactiveSearchedDetectiveTimeMillis();

            evaluateOne(investigation, threshold, now);
        }
    }

    private void evaluateOne(@NotNull Investigation<?, ?> investigation, long thresholdMillis, long now) {
        UUID investigationId = investigation.uniqueIdentifier();

        // Resolves in-memory and completes immediately; never blocked on, per InvestigationAccessHelper.
        investigationProgressManager.get()
                .listSessionsByInvestigation(investigationId)
                .thenAccept(sessions -> {
                    long lastActivityAt = latestActivity(sessions)
                            .orElseGet(() -> firstSeenAt.computeIfAbsent(investigationId, _ -> now));

                    if (now - lastActivityAt <= thresholdMillis) {
                        return;
                    }

                    demote(investigation, thresholdMillis);
                })
                .exceptionally(throwable -> {
                    StyledLog.warn(logger, "Inactivity",
                            "Could not read sessions for investigation " + investigationId.toString(), throwable);
                    return null;
                });
    }

    /**
     * Schedules the demotion on the main thread. The sweep may run from a packet listener thread, and
     * changing the status fires a Bukkit event and touches the crime scene.
     */
    private void demote(@NotNull Investigation<?, ?> investigation, long thresholdMillis) {
        UUID investigationId = investigation.uniqueIdentifier();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            InvestigationLifecycleService lifecycleService;
            try {
                lifecycleService = investigationLifecycleService.get();
            } catch (IllegalStateException notReady) {
                return;
            }

            String reason = detectiveNotificationConfig.get().inactivityReasonAfter(thresholdMillis);
            // Re-read the status: it may have changed between the sweep and this tick.
            switch (investigation.status()) {
                case OPEN -> lifecycleService.releaseToReported(investigation, reason);
                case SEARCHED -> lifecycleService.markCold(investigation, reason);
            }

            // The clock is done whatever the status is now. A case that changed since the sweep and
            // comes back open or searched is timed afresh from when a sweep next sees it.
            firstSeenAt.remove(investigationId);
        });
    }

    /**
     * @return the most recent activity across the active sessions of whoever holds the case.
     * Updated-at survives restarts (persisted and restored with the session), so a restart neither
     * grants a fresh clock nor ages the case; startedAt is the floor for sessions that never
     * recorded any activity.
     */
    private @NotNull OptionalLong latestActivity(
            @NotNull Collection<InvestigationProgressSessionDto> sessions
    ) {
        return sessions.stream()
                .filter(DetectiveInactivityEvaluator::isActive)
                .mapToLong(session -> Math.max(session.startedAt(), session.updatedAt()))
                .max();
    }

    private static boolean isActive(@NotNull InvestigationProgressSessionDto session) {
        try {
            InvestigationProgressManager.SessionStatus status =
                    InvestigationProgressManager.SessionStatus.valueOf(session.status());
            return status == InvestigationProgressManager.SessionStatus.CREATED
                    || status == InvestigationProgressManager.SessionStatus.RUNNING
                    || status == InvestigationProgressManager.SessionStatus.PAUSED;
        } catch (IllegalArgumentException unknownStatus) {
            return true;
        }
    }

    private @NotNull Optional<InvestigationProgressSettings> progressConfig() {
        try {
            return Optional.of(investigationProgressConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}