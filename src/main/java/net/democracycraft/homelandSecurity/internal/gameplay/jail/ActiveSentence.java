package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryRow;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private final @NotNull JailHistoryRow facts;
    private @Nullable String reason;
    private @Nullable Long sentenceLengthMs;
    private @Nullable Long remainingMs;
    private @Nullable Long checkpointAtEpochMs;
    private @Nullable Boolean serving;

    ActiveSentence(@NotNull JailHistoryRow row) {
        this.facts = row;
        this.reason = row.reason();
        this.sentenceLengthMs = row.sentenceLengthMs();
        this.remainingMs = row.remainingMs();
        this.checkpointAtEpochMs = row.checkpointAtEpochMs();
        this.serving = row.serving();
    }

    /** The row as it stands now. */
    @NotNull JailHistoryRow toRow() {
        return new JailHistoryRow(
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

    @NotNull UUID getChangeUuid() {
        return facts.changeUuid();
    }

    @NotNull UUID getCriminalUniqueIdentifier() {
        return facts.criminalUniqueIdentifier();
    }

    @Nullable String getJailRegionIdentifier() {
        return facts.jailRegionIdentifier();
    }

    @Nullable Long getSentenceLengthMs() {
        return sentenceLengthMs;
    }

    @Nullable Long getRemainingMs() {
        return remainingMs;
    }

    @Nullable Long getCheckpointAtEpochMs() {
        return checkpointAtEpochMs;
    }

    @Nullable Boolean getServing() {
        return serving;
    }

    void setReason(@Nullable String reason) {
        this.reason = reason;
    }

    void setSentenceLengthMs(@Nullable Long sentenceLengthMs) {
        this.sentenceLengthMs = sentenceLengthMs;
    }

    void setRemainingMs(@Nullable Long remainingMs) {
        this.remainingMs = remainingMs;
    }

    void setCheckpointAtEpochMs(@Nullable Long checkpointAtEpochMs) {
        this.checkpointAtEpochMs = checkpointAtEpochMs;
    }

    void setServing(@Nullable Boolean serving) {
        this.serving = serving;
    }
}
