package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;

import java.util.UUID;

/**
 * Stores a fight snapshot for an investigation.
 * <p>
 * Design: 1:1 with investigation (PK == investigation_uuid).
 */
@Table("fights")
public interface FightsTableDao {

    @Column(name = "investigation_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @ForeignKey(
            referencesDao = InvestigationDao.class,
            referencesColumn = "investigation_unique_identifier",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "fight_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getFightUniqueIdentifier();

    @Column(name = "fight_start_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getFightStartEpochMs();

    @Column(name = "fight_end_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getFightEndEpochMs();
}
