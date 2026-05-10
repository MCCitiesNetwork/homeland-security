package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory implementation of {@link EmergencyManager}.
 * <p>
 * Stores reports in a concurrent map and returns completed futures. This is intended
 * as a first-stage implementation (no persistence). Later this can be swapped to a DB-backed impl.
 */
public class EmergencyManagerImp implements EmergencyManager {

    private final ConcurrentMap<UUID, EmergencyReportDto> reports = new ConcurrentHashMap<>();

    public EmergencyManagerImp() {
    }

    @NotNull
    @Override
    public CompletableFuture<EmergencyReportDto> submitReport(@NotNull UUID investigationId, @NotNull UUID reporter) {
        UUID reportId = UUID.randomUUID();
        long now = System.currentTimeMillis();
        EmergencyReportDto dto = new EmergencyReportDto(
                reportId,
                investigationId,
                reporter,
                now
        );
        reports.put(reportId, dto);
        // UI update happens when refreshing
        return CompletableFuture.completedFuture(dto);
    }

    @NotNull
    @Override
    public CompletableFuture<Collection<EmergencyReportDto>> getAllReports() {
        return CompletableFuture
                .completedFuture(
                        Collections.unmodifiableCollection(
                                reports.values()
                        )
                );
    }

    @NotNull
    @Override
    public CompletableFuture<EmergencyReportDto> getReport(@NotNull UUID reportId) {
        EmergencyReportDto dto = reports.get(reportId);
        if (dto == null) {
            return CompletableFuture
                    .failedFuture(
                            new IllegalArgumentException(
                                    "Report not found: " + reportId)
                    );
        }
        return CompletableFuture.completedFuture(dto);
    }

    @NotNull
    @Override
    public CompletableFuture<Void> removeReport(@NotNull UUID reportId) {
        reports.remove(reportId);
        // UI update happens when refreshing
        return CompletableFuture.completedFuture(null);
    }
}

