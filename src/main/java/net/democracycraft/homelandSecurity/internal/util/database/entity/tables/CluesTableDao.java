package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.ClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.ItemClueDaoImp;

import java.util.UUID;

/**
 * Concrete table that stores clue rows.
 * <p>
 * Note: This is a table-per-hierarchy style table. If you move to full table-per-leaf, this table
 * should be removed to avoid duplicating persisted clues.
 */
@Table(value = "clues", implementation = ItemClueDaoImp.class)
public interface CluesTableDao extends ClueDao, InvestigationKeyDao {

    @PrimaryKey
    @Column(name = "uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getUniqueIdentifier();

    @Override
    @Column(name = "investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @ForeignKey(
            referencesDao = InvestigationsTableDao.class,
            referencesColumn = "uuid",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();
}
