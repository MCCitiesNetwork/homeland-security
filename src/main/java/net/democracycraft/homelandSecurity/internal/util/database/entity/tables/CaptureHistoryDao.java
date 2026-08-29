package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * Stores arrest/capture history.
 * Records each time a criminal was captured with the wanted level at that moment.
 */
@Table("capture_history")
public interface CaptureHistoryDao {

	@Column(name = "capture_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
	@PrimaryKey
	UUID getCaptureUuid();

	@Column(name = "criminal_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
	@Index
	UUID getCriminalUniqueIdentifier();

	@Column(name = "captured_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
	long getCapturedAtEpochMs();

	@Column(name = "wanted_level_at_capture", nullable = false, type = SqlType.INT)
	int getWantedLevelAtCapture();

	@Column(name = "captured_by_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
	@Index
	UUID getCapturedByUniqueIdentifier();

	@Column(name = "metadata", nullable = true, type = SqlType.TEXT)
	String getMetadata();
}

