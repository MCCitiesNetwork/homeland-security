package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code police_records}. The cases an officer completed are worked out from the
 * investigations, not stored here.
 */
public record PoliceRecordRow(
        @NotNull UUID playerUniqueIdentifier,
        long createdAtEpochMs
) {
}
