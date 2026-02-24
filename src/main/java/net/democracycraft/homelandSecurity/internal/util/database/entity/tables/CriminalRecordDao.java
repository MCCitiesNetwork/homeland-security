package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * DAO for criminal records.
 * <p>
 * Stores wanted level - involved investigations are derived from InvestigationManager.
 */
@Table("criminal_records")
public interface CriminalRecordDao {

    @Column(name = "player_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    @Index
    UUID getPlayerUniqueIdentifier();

    @Column(name = "wanted_level", nullable = false, type = SqlType.INT)
    int getWantedLevel();

    @Column(name = "created_at_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getCreatedAtEpochMs();
}

