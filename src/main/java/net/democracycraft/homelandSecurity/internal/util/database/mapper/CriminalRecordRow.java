package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code criminal_records}: a player's wanted level. The cases they are involved in are
 * worked out from the investigations, not stored here.
 */
public record CriminalRecordRow(
        @NotNull UUID playerUniqueIdentifier,
        int wantedLevel,
        long createdAtEpochMs
) {
}
