package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code investigation_detectives}: a detective assigned to a case. The key is the
 * assignment, so one detective can hold several cases.
 */
public record DetectiveRow(
        @NotNull UUID assignmentUniqueIdentifier,
        @NotNull UUID investigationUniqueIdentifier,
        @NotNull UUID detectiveUniqueIdentifier,
        int progress
) {
}
