package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code investigations}, the parent every other case table hangs off.
 */
public record InvestigationRow(
        @NotNull String titlePlainText,
        @NotNull String status,
        long createdAtEpochMs,
        @NotNull String investigationType,
        @NotNull UUID investigationUniqueIdentifier
) {
}
