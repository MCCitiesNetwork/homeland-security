package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code InvestigationDetective}: a detective assigned to a case. The key is the
 * assignment, so one detective can hold several cases.
 */
public record DetectiveEntity(
        @NotNull UUID assignmentUniqueIdentifier,
        @NotNull UUID investigationUniqueIdentifier,
        @NotNull UUID detectiveUniqueIdentifier,
        int progress
) {
}
