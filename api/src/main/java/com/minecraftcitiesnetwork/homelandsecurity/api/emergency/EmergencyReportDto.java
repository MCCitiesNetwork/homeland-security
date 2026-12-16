package com.minecraftcitiesnetwork.homelandsecurity.api.emergency;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO representing an emergency report.
 */
public record EmergencyReportDto(
        @NotNull UUID id,
        @NotNull UUID investigationId,
        @NotNull UUID reporterId,
        long createdAtEpochMs
) {

    public EmergencyReportDto(
            @NotNull UUID id,
            @NotNull UUID investigationId,
            @NotNull UUID reporterId,
            long createdAtEpochMs
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.investigationId = Objects.requireNonNull(investigationId, "investigationId");
        this.reporterId = Objects.requireNonNull(reporterId, "reporterId");
        this.createdAtEpochMs = createdAtEpochMs;
    }
}
