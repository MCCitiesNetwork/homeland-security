package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * DTO for a capture (arrest) record.
 */
public interface CaptureHistoryDto extends Dto {
	@NotNull UUID captureUuid();
	@NotNull UUID criminalUniqueIdentifier();
	long capturedAtEpochMs();
	int wantedLevelAtCapture();
	@NotNull UUID capturedByUniqueIdentifier();
	/** The note recorded with the capture, or empty when it has none. */
	@NotNull Optional<String> metadata();
}

