package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.TameableCorpseClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.TameableCorpseClueTableDaoImp;

import java.util.UUID;

/**
 * Final table for tameable corpse clues.
 */
@Table(value = "tameable_corpse_clues", implementation = TameableCorpseClueTableDaoImp.class)
public interface TameableCorpseClueTableDao extends TameableCorpseClueDao, InvestigationKeyDao {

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
}
