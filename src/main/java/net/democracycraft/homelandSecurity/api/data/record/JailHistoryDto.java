package net.democracycraft.homelandSecurity.api.data.record;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.internal.data.record.JailHistoryDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * DTO for a jail history event (JAILED or RELEASED).
 */
public interface JailHistoryDto extends Dto {
	@NotNull UUID changeUuid();
	@NotNull UUID criminalUniqueIdentifier();
	@NotNull JailHistoryType eventType();
	long eventAtEpochMs();
	@Nullable String actorIdentifier();
	@Nullable String reason();
	@Nullable String jailRegionIdentifier();
	@Nullable Long sentenceLengthMs();
	@Nullable String metadata();

	/**
	 * Milliseconds still to be served as of {@link #checkpointAtEpochMs()}. Only present on the
	 * {@code JAIL} row acting as an active sentence; {@code null} on {@code RELEASE} rows.
	 */
	@Nullable Long remainingMs();

	/**
	 * Moment at which {@link #remainingMs()} was accurate.
	 */
	@Nullable Long checkpointAtEpochMs();

	/**
	 * Whether the sentence clock was running; {@code false} means paused (offline or fugitive).
	 */
	@Nullable Boolean serving();

	/**
	 * Creates a Jail event DTO directly from a JailHistoryDao entity.
	 *
	 * @param dao the DAO entity containing the database record
	 * @return a mapped JailHistoryDto for a jail event
	 */
	static @NotNull JailHistoryDto loadEntry(@NotNull JailHistoryDao dao) {
		return new JailHistoryDtoImp(
				dao.getChangeUuid(),
				dao.getCriminalUniqueIdentifier(),
				JailHistoryType.valueOf(dao.getEventType()),
				dao.getEventAtEpochMs(),
				dao.getActorIdentifier(),
				dao.getReason(),
				dao.getJailRegionIdentifier(),
				dao.getSentenceLengthMs(),
				dao.getMetadata(),
				dao.getRemainingMs(),
				dao.getCheckpointAtEpochMs(),
				dao.getServing()
		);
	}

	static @NotNull JailHistoryDto createJail(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@Nullable String metadata
	){
		return JailHistoryDtoImp.createJailEntry(
				criminalUUID,
				actorIdentifier,
				reason,
				jailRegionIdentifier,
				sentenceLengthMs,
				metadata
		);
	}

	static @NotNull JailHistoryDto createRelease(
			@NotNull UUID criminalUUID,
			@NotNull String actorIdentifier,
			@NotNull String reason,
			@NotNull String jailRegionIdentifier,
			long sentenceLengthMs,
			@Nullable String metadata
	){
		return JailHistoryDtoImp.createReleaseEntry(
				criminalUUID,
				actorIdentifier,
				reason,
				jailRegionIdentifier,
				sentenceLengthMs,
				metadata
		);
	}

	enum JailHistoryType {
		RELEASE("RELEASE"),
		JAIL("JAIL");

		private final @NotNull String id;

		public @NotNull String getId(){
			return id;
		}

		JailHistoryType(@NotNull String id){
			this.id = id;
		}
	}
}

