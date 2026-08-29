package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for award/audit history for progress sessions.
 */
@Table("investigation_session_awards")
public interface InvestigationSessionAwardsTableDao {

    @Column(name = "award_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getAwardId();

    @Column(name = "session_id", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getSessionId();

    @Column(name = "amount", nullable = false, type = SqlType.INT)
    int getAmount();

    @Column(name = "reason", nullable = true, type = SqlType.VARCHAR, length = 255)
    String getReason();

    @Column(name = "awarded_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getAwardedAtEpochMs();
}

