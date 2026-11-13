package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code capture_history}: a criminal captured, with the wanted level they had then.
 */
public record CaptureHistoryRow(
        @NotNull UUID captureUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long capturedAtEpochMs,
        int wantedLevelAtCapture,
        @NotNull UUID capturedByUniqueIdentifier,
        @Nullable String metadata
) {
}
