package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manager for emergency reports ("911").
 * <p>
 * This interface defines a minimal async API for submitting and querying emergency reports.
 */
public interface EmergencyManager {

    @NotNull CompletableFuture<EmergencyReportDto> submitReport(@NotNull UUID investigationId, @NotNull UUID reporter);

    @NotNull CompletableFuture<Collection<EmergencyReportDto>> getAllReports();

    @NotNull CompletableFuture<EmergencyReportDto> getReport(@NotNull UUID reportId);

    @NotNull CompletableFuture<Void> removeReport(@NotNull UUID reportId);

}

