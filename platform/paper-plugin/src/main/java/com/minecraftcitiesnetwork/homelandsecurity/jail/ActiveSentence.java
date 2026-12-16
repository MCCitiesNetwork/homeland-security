package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * A sentence being served: the player's latest {@code JAIL} row, held in memory while its working
 * columns change.
 * <p>
 * The sentencing facts are fixed. The clock ({@code remainingMs}, {@code checkpointAtEpochMs},
 * {@code serving}) moves as the prisoner serves, and the reason and length move only when a deleted
 * case is taken off the jailing. {@link #toRow()} is what gets written.
 */
final class ActiveSentence {

    private final @NotNull JailHistoryEntity facts;
    private @Nullable String reason;
    private @Nullable Long sentenceLengthMs;
    private @Nullable Long remainingMs;
    private @Nullable Long checkpointAtEpochMs;
    private @Nullable Boolean serving;

    ActiveSentence(@NotNull JailHistoryEntity row) {
        this.facts = row;
        this.reason = row.reason();
        this.sentenceLengthMs = row.sentenceLengthMs();
        this.remainingMs = row.remainingMs();
        this.checkpointAtEpochMs = row.checkpointAtEpochMs();
        this.serving = row.serving();
    }

    /** The row as it stands now. */
    @NotNull JailHistoryEntity toRow() {
        return new JailHistoryEntity(
                facts.changeUuid(),
                facts.criminalUniqueIdentifier(),
                facts.eventType(),
                facts.eventAtEpochMs(),
                facts.actorIdentifier(),
                reason,
                facts.jailRegionIdentifier(),
                sentenceLengthMs,
                facts.releaseReason(),
                facts.metadata(),
                remainingMs,
                checkpointAtEpochMs,
                serving
        );
    }

    @NotNull UUID changeUuid() {
        return facts.changeUuid();
    }

    @NotNull UUID criminalUniqueIdentifier() {
        return facts.criminalUniqueIdentifier();
    }

    @NotNull Optional<String> jailRegionIdentifier() {
        return Optional.ofNullable(facts.jailRegionIdentifier());
    }

    @NotNull OptionalLong sentenceLengthMs() {
        return sentenceLengthMs == null ? OptionalLong.empty() : OptionalLong.of(sentenceLengthMs);
    }

    @NotNull OptionalLong remainingMs() {
        return remainingMs == null ? OptionalLong.empty() : OptionalLong.of(remainingMs);
    }

    @NotNull OptionalLong checkpointAtEpochMs() {
        return checkpointAtEpochMs == null ? OptionalLong.empty() : OptionalLong.of(checkpointAtEpochMs);
    }

    /** Whether the clock is running. A row that never said so is not serving. */
    boolean serving() {
        return Boolean.TRUE.equals(serving);
    }

    void setReason(@NotNull String reason) {
        this.reason = reason;
    }

    void clearReason() {
        this.reason = null;
    }

    void setSentenceLengthMs(long sentenceLengthMs) {
        this.sentenceLengthMs = sentenceLengthMs;
    }

    void clearSentenceLengthMs() {
        this.sentenceLengthMs = null;
    }

    void setRemainingMs(long remainingMs) {
        this.remainingMs = remainingMs;
    }

    void setCheckpointAtEpochMs(long checkpointAtEpochMs) {
        this.checkpointAtEpochMs = checkpointAtEpochMs;
    }

    void setServing(boolean serving) {
        this.serving = serving;
    }
}
