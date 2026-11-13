package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code jail_history}: a jailing, a recapture or a release.
 * <p>
 * The most recent {@code JAIL} row of a player doubles as their <em>active sentence</em>. Its three
 * working columns ({@code remaining_ms}, {@code checkpoint_at_epoch_ms}, {@code serving}) change as
 * the sentence is served. The sentencing facts (event time, sentence length, actor, reason, region)
 * stay as they were. {@code RELEASE} rows leave the working columns {@code null}.
 *
 * @param remainingMs         milliseconds of the sentence still to be served, as of
 *                            {@code checkpointAtEpochMs}
 * @param checkpointAtEpochMs the moment {@code remainingMs} was accurate
 * @param serving             whether the sentence clock is running; {@code false} means paused
 *                            (player offline or fugitive)
 */
public record JailHistoryRow(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        @NotNull String eventType,
        long eventAtEpochMs,
        @Nullable String actorIdentifier,
        @Nullable String reason,
        @Nullable String jailRegionIdentifier,
        @Nullable Long sentenceLengthMs,
        @Nullable String releaseReason,
        @Nullable String metadata,
        @Nullable Long remainingMs,
        @Nullable Long checkpointAtEpochMs,
        @Nullable Boolean serving
) {
}
