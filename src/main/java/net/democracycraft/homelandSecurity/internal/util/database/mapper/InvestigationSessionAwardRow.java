package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code investigation_session_awards}: why a progress session was given points. The
 * session row keeps only the totals; this is the only record of each award.
 */
public record InvestigationSessionAwardRow(
        @NotNull UUID awardId,
        @NotNull UUID sessionId,
        int amount,
        @Nullable String reason,
        long awardedAtEpochMs
) {
}
