package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.PlayerCorpseClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.PlayerCorpseClueTableDaoImp;

import java.util.UUID;

/**
 * Final table for player corpse clues.
 * <p>
 * Clues are keyed by {@code investigation_uuid} (no separate DB UUID identity).
 */
@Table(value = "player_corpse_clues", implementation = PlayerCorpseClueTableDaoImp.class)
public interface PlayerCorpseClueTableDao extends PlayerCorpseClueDao {

    @Override //override to set as primary key and add foreign key constraint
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
