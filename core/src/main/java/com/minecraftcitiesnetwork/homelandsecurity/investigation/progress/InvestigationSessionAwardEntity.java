package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code InvestigationSessionAward}: why a progress session was given points. The
 * session row keeps only the totals; this is the only record of each award.
 */
public record InvestigationSessionAwardEntity(
        @NotNull UUID awardId,
        @NotNull UUID sessionId,
        int amount,
        @Nullable String reason,
        long awardedAtEpochMs
) {
}
