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

	/**
	 * A recapture: the sentence the fugitive ran from is picked back up, not restarted.
	 * <p>
	 * No sentence length, deliberately. The {@code JAIL} row it belongs to holds the time owed and
	 * goes on changing after this; a copy taken here would be a second sentence on the record - the
	 * very thing a recapture exists to avoid - and stale as soon as the clock moved.
	 */
	public static @NotNull JailHistoryDto createRecaptureEntry(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			@Nullable String metadata
	){
		return closedEntry(JailHistoryType.RECAPTURE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, null, metadata);
	}

	public static @NotNull JailHistoryDto createReleaseEntry(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@Nullable String metadata
	){
		return closedEntry(JailHistoryType.RELEASE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, sentenceLengthMs, metadata);
	}

	/**
	 * An entry with no clock of its own: whatever it records is over, so the three serving columns
	 * are null and the screens read it as finished.
	 */
	private static @NotNull JailHistoryDto closedEntry(
			@NotNull JailHistoryType eventType,
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			@Nullable Long sentenceLengthMs,
			@Nullable String metadata
	){
		return new JailHistoryDtoImp(
				UUID.randomUUID(),
				criminalUUID,
				eventType,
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

