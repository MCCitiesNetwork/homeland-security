package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.FightsTableDaoImp;

import java.util.UUID;

/**
 * Stores a fight snapshot for an investigation.
 * <p>
 * Design: 1:1 with investigation (PK == investigation_uuid).
 */
@Table(value = "fights", implementation = FightsTableDaoImp.class)
public interface FightsTableDao extends Dao, InvestigationKeyDao {

    @Override
    @PrimaryKey
    @Column(name = "investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @ForeignKey(
            referencesDao = InvestigationsTableDao.class,
            referencesColumn = "uuid",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "fight_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index
    UUID getFightUniqueIdentifier();

    @Column(name = "fight_start_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getFightStartEpochMs();

    @Column(name = "fight_end_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getFightEndEpochMs();
}
