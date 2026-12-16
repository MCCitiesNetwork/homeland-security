package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code Investigation}, the parent every other case table hangs off.
 */
public record InvestigationEntity(
        @NotNull String titlePlainText,
        @NotNull String status,
        long createdAtEpochMs,
        @NotNull String investigationType,
        @NotNull UUID investigationUniqueIdentifier
) {
}
