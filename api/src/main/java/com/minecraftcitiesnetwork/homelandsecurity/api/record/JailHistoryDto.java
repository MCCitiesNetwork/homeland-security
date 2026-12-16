package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * DTO for a jail history event (JAILED, RECAPTURED or RELEASED).
 *
 * @param metadata the note recorded with this event - a readable line such as {@code Surrendered}, not structured
 * 		data. Whatever is here is shown to players as it is, the same as the wanted ledger's note. Empty when the
 * 		event has none.
 * @param remainingMs milliseconds still to be served as of {@link #checkpointAtEpochMs()}. Only present on the
 * 		{@code JAIL} row acting as an active sentence; empty on {@code RELEASE} rows.
 * @param checkpointAtEpochMs moment at which {@link #remainingMs()} was accurate. Empty where it is not kept.
 * @param serving whether the sentence clock was running; {@code false} means paused (offline or fugitive).
 * 		Also {@code false} on an entry that keeps no clock, such as a recapture or release: the stored
 * 		column is empty there, and nothing tells that from paused.
 */
public record JailHistoryDto(
		@NotNull UUID changeUuid,
		@NotNull UUID criminalUniqueIdentifier,
		@NotNull JailHistoryType eventType,
		long eventAtEpochMs,
		@NotNull Optional<String> actorIdentifier,
		@NotNull Optional<String> reason,
		@NotNull Optional<String> jailRegionIdentifier,
		@NotNull OptionalLong sentenceLengthMs,
		@NotNull Optional<String> metadata,
		@NotNull OptionalLong remainingMs,
		@NotNull OptionalLong checkpointAtEpochMs,
		boolean serving

) implements Dto {

	/**
	 * This entry with a new reason and sentence state, and nothing else changed.
	 *
	 * @param newReason the reason now on the entry
	 * @param newSentenceLengthMs the sentence length now on the entry
	 * @param newRemainingMs the time still to serve now on the entry
	 * @param newCheckpointAtEpochMs the moment {@code newRemainingMs} was accurate
	 * @param nowServing whether the clock is running
	 */
	public @NotNull JailHistoryDto withSentenceState(
			@NotNull Optional<String> newReason,
			@NotNull OptionalLong newSentenceLengthMs,
			@NotNull OptionalLong newRemainingMs,
			@NotNull OptionalLong newCheckpointAtEpochMs,
			boolean nowServing
	) {
		return new JailHistoryDto(changeUuid, criminalUniqueIdentifier, eventType, eventAtEpochMs, actorIdentifier,
				newReason, jailRegionIdentifier, newSentenceLengthMs, metadata, newRemainingMs,
				newCheckpointAtEpochMs, nowServing);
	}

	public static @NotNull JailHistoryDto createJail(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs
	){
		return jailEntry(criminalUUID, actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, Optional.empty());
	}

	public static @NotNull JailHistoryDto createJail(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@NotNull String metadata
	){
		return jailEntry(criminalUUID, actorIdentifier, reason, jailRegionIdentifier, sentenceLengthMs, Optional.of(metadata));
	}

	/**
	 * A recapture: the sentence the fugitive ran from is picked back up, not restarted.
	 * <p>
	 * No sentence length, deliberately. The {@code JAIL} row it belongs to holds the time owed and
	 * goes on changing after this; a copy taken here would be a second sentence on the record - the
	 * very thing a recapture exists to avoid - and stale as soon as the clock moved.
	 */
	public static @NotNull JailHistoryDto createRecapture(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier
	){
		return closedEntry(JailHistoryType.RECAPTURE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, OptionalLong.empty(), Optional.empty());
	}

	/** A recapture with a note. */
	public static @NotNull JailHistoryDto createRecapture(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			@NotNull String metadata
	){
		return closedEntry(JailHistoryType.RECAPTURE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, OptionalLong.empty(), Optional.of(metadata));
	}

	public static @NotNull JailHistoryDto createRelease(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs
	){
		return closedEntry(JailHistoryType.RELEASE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, OptionalLong.of(sentenceLengthMs), Optional.empty());
	}

	/** A release with a note. */
	public static @NotNull JailHistoryDto createRelease(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@NotNull String metadata
	){
		return closedEntry(JailHistoryType.RELEASE, criminalUUID, actorIdentifier, reason,
				jailRegionIdentifier, OptionalLong.of(sentenceLengthMs), Optional.of(metadata));
	}

	private static @NotNull JailHistoryDto jailEntry(
		@NotNull UUID criminalUUID,
		@NotNull String actorIdentifier,
		@NotNull String reason,
		@NotNull String jailRegionIdentifier,
		long sentenceLengthMs,
		@NotNull Optional<String> metadata
	){
		// A fresh jail entry is a full, running sentence: nothing served yet.
		return new JailHistoryDto(
				UUID.randomUUID(),
				criminalUUID,
				JailHistoryType.JAIL,
				System.currentTimeMillis(),
				Optional.of(actorIdentifier),
				Optional.of(reason),
				Optional.of(jailRegionIdentifier),
				OptionalLong.of(sentenceLengthMs),
				metadata,
				OptionalLong.of(sentenceLengthMs),
				OptionalLong.of(System.currentTimeMillis()),
				true
		);
	}

	/**
	 * An entry with no clock of its own: whatever it records is over, so the three serving columns
	 * are empty and the screens read it as finished.
	 */
	private static @NotNull JailHistoryDto closedEntry(
			@NotNull JailHistoryType eventType,
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			@NotNull OptionalLong sentenceLengthMs,
			@NotNull Optional<String> metadata
	){
		return new JailHistoryDto(
				UUID.randomUUID(),
				criminalUUID,
				eventType,
				System.currentTimeMillis(),
				Optional.of(actorIdentifier),
				Optional.of(reason),
				Optional.of(jailRegionIdentifier),
				sentenceLengthMs,
				metadata,
				OptionalLong.empty(),
				OptionalLong.empty(),
				false
		);
	}

	public enum JailHistoryType {
		RELEASE("RELEASE"),
		JAIL("JAIL"),
		/**
		 * A fugitive brought back in. Not a new sentence - the {@code JAIL} row they escaped from
		 * keeps the time owed - but it does answer for the escape, so the charge ledger counts it
		 * the same way it counts a jailing.
		 */
		RECAPTURE("RECAPTURE");

		private final @NotNull String id;

		public @NotNull String id(){
			return id;
		}

		JailHistoryType(@NotNull String id){
			this.id = id;
		}
	}
}

