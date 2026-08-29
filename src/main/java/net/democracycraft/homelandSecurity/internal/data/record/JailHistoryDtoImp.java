package net.democracycraft.homelandSecurity.internal.data.record;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Implementation of JailHistoryDto.
 */
public record JailHistoryDtoImp(
		@NotNull UUID changeUuid,
		@NotNull UUID criminalUniqueIdentifier,
		@NotNull JailHistoryType eventType,
		long eventAtEpochMs,
		@Nullable String actorIdentifier,
		@Nullable String reason,
		@Nullable String jailRegionIdentifier,
		@Nullable Long sentenceLengthMs,
		@Nullable String metadata,
		@Nullable Long remainingMs,
		@Nullable Long checkpointAtEpochMs,
		@Nullable Boolean serving

) implements JailHistoryDto {

	public static @NotNull JailHistoryDto createJailEntry(
		@NotNull UUID criminalUUID,
		@NotNull String actorIdentifier,
		@NotNull String reason,
		@NotNull String jailRegionIdentifier,
		long sentenceLengthMs,
		@Nullable String metadata
	){
		// A fresh jail entry is a full, running sentence: nothing served yet.
		return new JailHistoryDtoImp(
				UUID.randomUUID(),
				criminalUUID,
				JailHistoryType.JAIL,
				System.currentTimeMillis(),
				actorIdentifier,
				reason,
				jailRegionIdentifier,
				sentenceLengthMs,
				metadata,
				sentenceLengthMs,
				System.currentTimeMillis(),
				true
		);
	}

	public static @NotNull JailHistoryDto createReleaseEntry(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@Nullable String metadata
	){
		return new JailHistoryDtoImp(
				UUID.randomUUID(),
				criminalUUID,
				JailHistoryType.RELEASE,
				System.currentTimeMillis(),
				actorIdentifier,
				reason,
				jailRegionIdentifier,
				sentenceLengthMs,
				metadata,
				null,
				null,
				null
		);
	}

}

