package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for wanted level history entries.
 * <p>
 * Records each capture event with the wanted level at time of capture.
 */
@Table("wanted_level_history")
public interface WantedLevelHistoryDao {

    @Column(name = "criminal_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getCriminalUniqueIdentifier();

    @Column(name = "captured_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    @PrimaryKey
    long getCapturedAtEpochMs();

    @Column(name = "wanted_level_at_capture", nullable = false, type = SqlType.INT)
    int getWantedLevelAtCapture();

    @Column(name = "captured_by_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getCapturedByUniqueIdentifier();
}
