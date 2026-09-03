package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;

import java.util.UUID;

/**
 * Subtype table for murder investigations.
 * <p>
 * This table stores only murder-specific fields and is linked 1:1 to the canonical row in
 * {@code investigations} via {@code investigation_uuid}.
 * <p>
 */
@Table("murder-investigations")
public interface MurderInvestigationDao {

    /**
     * Foreign key to the canonical investigation row. This is also the primary key of this subtype table.
     */
    @Column(name = "investigation_unique_identifier", type = SqlType.VARCHAR, length = 36)
    @ForeignKey(
            referencesDao = InvestigationDao.class,
            referencesColumn = "investigation_unique_identifier",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    @PrimaryKey
    UUID getInvestigationUniqueIdentifier();

    /**
     * Cache, not the source of truth.
     * <p>
     * Recomputed from the stored attacks every time a case is loaded, so a change to the
     * self-defence rule reaches cases that already exist. It was read back verbatim once, which
     * meant every case decided under a wrong rule kept its wrong answer for good - and the rule was
     * wrong, so the fix repaired nothing until this became a cache.
     */
    @Column(name = "is_self_defence", type = SqlType.BOOLEAN, nullable = false)
    boolean isSelfDefence();

    /**
     * Optional reference to the (player/entity) corpse clue row linked to the same investigation.
     * <p>
     * This is intentionally the corpse clue's {@code investigation_uuid} (NOT a separate clue UUID).
     */
    @Column(name = "corpse_clue_investigation_uuid", type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getCorpseClueInvestigationUniqueIdentifier();

    @Column(name = "death_cause", type = SqlType.VARCHAR, length = 128, nullable = false)
    String getDeathCause();
}
