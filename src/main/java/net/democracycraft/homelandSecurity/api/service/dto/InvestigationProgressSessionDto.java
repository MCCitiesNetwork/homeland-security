package net.democracycraft.homelandSecurity.api.service.dto;

import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;

/**
 * Read-only snapshot DTO representing an investigation session's progress.
 *
 * @param processedClueIds clues brushed out of the crime scene
 * @param scannedClueIds   clues analysed with the investigation scanner; tracked apart from
 *                         {@code processedClueIds} because brushing and scanning are different acts
 */
public record InvestigationProgressSessionDto(
        @NotNull UUID sessionId,
        @NotNull UUID investigationId,
        @NotNull UUID playerId,
        int points,
        int cluesFound,
        @NotNull Set<UUID> processedClueIds,
        @NotNull Set<UUID> scannedClueIds,
        @NotNull String status,
        long startedAt,
        long updatedAt,
        @NotNull Long endedAt
) implements Dto {

    public InvestigationProgressSessionDto(
            @NotNull UUID sessionId,
            @NotNull UUID investigationId,
            @NotNull UUID playerId,
            int points,
            int cluesFound,
            @NotNull Set<UUID> processedClueIds,
            @NotNull Set<UUID> scannedClueIds,
            @NotNull String status,
            long startedAt,
            long updatedAt,
            @NotNull Long endedAt
    ) {
        this.sessionId = sessionId;
        this.investigationId = investigationId;
        this.playerId = playerId;
        this.points = points;
        this.cluesFound = cluesFound;
        this.processedClueIds = Set.copyOf(processedClueIds);
        this.scannedClueIds = Set.copyOf(scannedClueIds);
        this.status = status;
        this.startedAt = startedAt;
        this.updatedAt = updatedAt;
        this.endedAt = endedAt;
    }
}
