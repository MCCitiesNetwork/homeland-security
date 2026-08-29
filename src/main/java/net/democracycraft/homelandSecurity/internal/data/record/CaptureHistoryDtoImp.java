package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.CaptureHistoryDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
		@Nullable String metadata
) implements CaptureHistoryDto {
}

