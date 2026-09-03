package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig;
import net.democracycraft.homelandSecurity.internal.service.InvestigationLifecycleService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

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

    private final @NotNull HomelandSecurity plugin;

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
    private final Map<UUID, Long> firstSeenAt = new ConcurrentHashMap<>();

    private final AtomicLong lastEvaluationAt = new AtomicLong(0L);
    private final AtomicBoolean evaluating = new AtomicBoolean(false);
    private volatile boolean armed = false;

    public DetectiveInactivityEvaluator(
            @NotNull HomelandSecurity plugin,
            @NotNull Supplier<Collection<Investigation<?, ?>>> investigationSupplier
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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

        InvestigationProgressConfig config = progressConfig();
        if (config == null) {
            return;
        }

        if (!config.isOpenInactivityEnabled() && !config.isSearchedInactivityEnabled()) {
            return;
        }

        long now = System.currentTimeMillis();
        long previous = lastEvaluationAt.get();
        if (now - previous < config.getInactivityCheckIntervalMillis()) {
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
            StyledLog.warn(plugin.getComponentLogger(), Component.text()
                    .append(Component.text("[Inactivity] ", NamedTextColor.GOLD))
                    .append(Component.text("Sweep failed: " + exception.getMessage(), NamedTextColor.RED))
                    .build());
        } finally {
            evaluating.set(false);
        }
    }

    private void evaluate(@NotNull InvestigationProgressConfig config, long now) {
        for (Investigation<?, ?> investigation : investigationSupplier.get()) {
            InvestigationStatus status = investigation.getStatus();

            boolean openRule = status == InvestigationStatus.OPEN && config.isOpenInactivityEnabled();
            boolean searchedRule = status == InvestigationStatus.SEARCHED && config.isSearchedInactivityEnabled();

            if (!openRule && !searchedRule) {
                continue;
            }

            long threshold = openRule
                    ? config.getInactiveOpenDetectiveTimeMillis()
                    : config.getInactiveSearchedDetectiveTimeMillis();

            evaluateOne(investigation, threshold, now);
        }
    }

    private void evaluateOne(@NotNull Investigation<?, ?> investigation, long thresholdMillis, long now) {
        UUID investigationId = investigation.getUniqueIdentifier();

        // Resolves in-memory and completes immediately; never blocked on, per InvestigationAccessHelper.
        plugin.getInvestigationProgressManager()
                .listSessionsByInvestigation(investigationId)
                .thenAccept(sessions -> {
                    long lastActivityAt = latestActivity(sessions)
                            .orElseGet(() -> firstSeenAt.computeIfAbsent(investigationId, ignored -> now));

                    if (now - lastActivityAt <= thresholdMillis) {
                        return;
                    }

                    demote(investigation, thresholdMillis);
                })
                .exceptionally(throwable -> {
                    StyledLog.warn(plugin.getComponentLogger(), Component.text()
                            .append(Component.text("[Inactivity] ", NamedTextColor.GOLD))
                            .append(Component.text("Could not read sessions for investigation ", NamedTextColor.GRAY))
                            .append(Component.text(investigationId.toString(), NamedTextColor.YELLOW))
                            .append(Component.text(": " + throwable.getMessage(), NamedTextColor.RED))
                            .build());
                    return null;
                });
    }

    /**
     * Schedules the demotion on the main thread. The sweep may run from a packet listener thread, and
     * changing the status fires a Bukkit event and touches the crime scene.
     */
    private void demote(@NotNull Investigation<?, ?> investigation, long thresholdMillis) {
        UUID investigationId = investigation.getUniqueIdentifier();
        String reason = "no case activity for over " + (thresholdMillis / 3_600_000L) + " hour(s)";

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            InvestigationLifecycleService lifecycleService;
            try {
                lifecycleService = plugin.getInvestigationLifecycleService();
            } catch (IllegalStateException notReady) {
                return;
            }

            // Re-read the status: it may have changed between the sweep and this tick.
            switch (investigation.getStatus()) {
                case OPEN -> lifecycleService.releaseToReported(investigation, reason);
                case SEARCHED -> lifecycleService.markCold(investigation, reason);
                default -> {
                    return;
                }
            }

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

    private @Nullable InvestigationProgressConfig progressConfig() {
        try {
            return plugin.getInvestigationProgressConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}