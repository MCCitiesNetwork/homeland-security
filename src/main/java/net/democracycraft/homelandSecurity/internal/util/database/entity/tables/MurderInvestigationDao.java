package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.MurderInvestigationDaoImp;

import java.util.UUID;

/**
 * Subtype table for murder investigations.
 * <p>
 * This table stores ONLY murder-specific fields and is linked 1:1 to the canonical row in
 * {@code investigations} via {@code investigation_uuid}.
 * <p>
 */
@Table(value = "murder_investigations", implementation = MurderInvestigationDaoImp.class)
public interface MurderInvestigationDao extends Dao, InvestigationKeyDao {

    /**
     * Foreign key to the canonical investigation row. This is also the primary key of this subtype table.
     */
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

    @Column(name = "self_defence", type = SqlType.BOOLEAN, nullable = false, defaultExpr = "0")
    boolean isSelfDefence();

    /**
     * Optional reference to the (player/entity) corpse clue row linked to the same investigation.
     * <p>
     * This is intentionally the corpse clue's {@code investigation_uuid} (NOT a separate clue UUID).
     */
    @Column(name = "corpse_clue_investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = true)
    @Index
    UUID getCorpseClueInvestigationUniqueIdentifier();

    @Column(name = "death_cause", type = SqlType.VARCHAR, length = 64, nullable = false, defaultExpr = "'UNKNOWN'")
    String getDeathCause();
}
