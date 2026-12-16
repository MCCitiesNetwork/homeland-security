package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code CaptureHistory}: a criminal captured, with the wanted level they had then.
 */
public record CaptureHistoryEntity(
        @NotNull UUID captureUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long capturedAtEpochMs,
        int wantedLevelAtCapture,
        @NotNull UUID capturedByUniqueIdentifier,
        @Nullable String metadata
) {
}
