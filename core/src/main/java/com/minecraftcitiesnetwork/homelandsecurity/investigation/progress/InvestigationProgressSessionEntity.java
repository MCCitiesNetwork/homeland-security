package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code InvestigationProgressSession}: a detective's work on one case.
 *
 * @param endedAtEpochMs when the session closed, or null while it is open
 */
public record InvestigationProgressSessionEntity(
        @NotNull UUID sessionId,
        @NotNull UUID investigationId,
        @NotNull UUID detectiveId,
        int points,
        int cluesFound,
        @NotNull String status,
        long startedAtEpochMs,
        long updatedAtEpochMs,
        @Nullable Long endedAtEpochMs
) {
}
