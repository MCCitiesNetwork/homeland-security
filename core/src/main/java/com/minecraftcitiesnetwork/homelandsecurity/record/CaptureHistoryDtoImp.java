package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CaptureHistoryDto;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Implementation of CaptureHistoryDto.
 */
public record CaptureHistoryDtoImp(
		@NotNull UUID captureUuid,
		@NotNull UUID criminalUniqueIdentifier,
		long capturedAtEpochMs,
		int wantedLevelAtCapture,
		@NotNull UUID capturedByUniqueIdentifier,
		@NotNull Optional<String> metadata
) implements CaptureHistoryDto {
}

