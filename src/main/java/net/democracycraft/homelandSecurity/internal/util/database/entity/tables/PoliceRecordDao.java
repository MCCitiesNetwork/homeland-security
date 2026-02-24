package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for police records.
 * <p>
 * Stores minimal data - completed investigations are derived from InvestigationManager.
 */
@Table("police_records")
public interface PoliceRecordDao {

    @Column(name = "player_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    @Index
    UUID getPlayerUniqueIdentifier();

    @Column(name = "created_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getCreatedAtEpochMs();
}

