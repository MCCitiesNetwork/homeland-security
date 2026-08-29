package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for persisted investigation progress sessions.
 */
@Table("investigation_progress_sessions")
public interface InvestigationProgressSessionsTableDao {

    @Column(name = "session_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getSessionId();

    @Column(name = "investigation_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getInvestigationId();

    @Column(name = "detective_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getDetectiveId();

    @Column(name = "points", nullable = false, type = SqlType.INT)
    int getPoints();

    @Column(name = "clues_found", nullable = false, type = SqlType.INT)
    int getCluesFound();

    @Column(name = "status", nullable = false, type = SqlType.VARCHAR, length = 32)
    String getStatus();

    @Column(name = "started_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getStartedAtEpochMs();

    @Column(name = "updated_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getUpdatedAtEpochMs();

    @Column(name = "ended_at_epoch_ms", nullable = true, type = SqlType.BIGINT)
    Long getEndedAtEpochMs();
}

