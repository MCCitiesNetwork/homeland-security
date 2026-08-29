package net.democracycraft.homelandSecurity.api.data.record;

import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
	@Nullable String metadata();
}

