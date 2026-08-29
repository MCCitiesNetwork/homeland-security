package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * Stores jail events (both jailing and release).
 * Records when a player is jailed, released, and the reasons/metadata.
 * <p>
 * The most recent {@code JAIL} row of a player doubles as their <em>active sentence</em>: its three
 * working columns ({@code remaining_ms}, {@code checkpoint_at_epoch_ms}, {@code serving}) are
 * mutated in place by the {@code JailingManager} as the sentence is served. The sentencing facts
 * (event time, sentence length, actor, reason, region) stay immutable, and {@code RELEASE} rows
 * leave the working columns {@code null}.
 */
@Table("jail_history")
public interface JailHistoryDao {

	@Column(name = "change_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
	@PrimaryKey
	UUID getChangeUuid();

	@Column(name = "criminal_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
	@Index
	UUID getCriminalUniqueIdentifier();

	@Column(name = "event_type", nullable = false, type = SqlType.VARCHAR, length = 16)
	String getEventType();

	@Column(name = "event_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
	long getEventAtEpochMs();

	@Column(name = "actor_identifier", nullable = true, type = SqlType.VARCHAR, length = 255)
	String getActorIdentifier();

	@Column(name = "reason", nullable = true, type = SqlType.TEXT)
	String getReason();

	@Column(name = "jail_region_identifier", nullable = true, type = SqlType.VARCHAR, length = 255)
	String getJailRegionIdentifier();

	@Column(name = "sentence_length_ms", nullable = true, type = SqlType.BIGINT)
	Long getSentenceLengthMs();

	@Column(name = "release_reason", nullable = true, type = SqlType.VARCHAR, length = 64)
	String getReleaseReason();

	@Column(name = "metadata", nullable = true, type = SqlType.TEXT)
	String getMetadata();

	/**
	 * Milliseconds of the sentence still to be served, as of {@link #getCheckpointAtEpochMs()}.
	 */
	@Column(name = "remaining_ms", nullable = true, type = SqlType.BIGINT)
	Long getRemainingMs();

	/**
	 * Moment at which {@link #getRemainingMs()} was accurate.
	 */
	@Column(name = "checkpoint_at_epoch_ms", nullable = true, type = SqlType.BIGINT)
	Long getCheckpointAtEpochMs();

	/**
	 * Whether the sentence clock is currently running. {@code false} means paused
	 * (player offline or fugitive).
	 */
	@Column(name = "serving", nullable = true, type = SqlType.BOOLEAN)
	Boolean getServing();
}

