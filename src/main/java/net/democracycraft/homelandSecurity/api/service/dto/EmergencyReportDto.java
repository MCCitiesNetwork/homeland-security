package net.democracycraft.homelandSecurity.api.service.dto;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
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

    @Override
    @NotNull
    public UUID id() {
        return id;
    }

    @Override
    @NotNull
    public UUID investigationId() {
        return investigationId;
    }

    @Override
    @NotNull
    public UUID reporterId() {
        return reporterId;
    }
}

