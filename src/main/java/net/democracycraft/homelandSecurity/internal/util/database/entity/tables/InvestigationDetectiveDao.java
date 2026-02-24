package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;

import java.util.UUID;

/**
 * DAO for storing detective assignments to investigations.
 * <p>
 * Stores the detective's UUID, their progress on the investigation, and links to the parent investigation.
 * When an investigation is deleted, all detective assignments are cascade deleted.
 */
@Table("investigation_detectives")
public interface InvestigationDetectiveDao {

    @Column(name = "investigation_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @ForeignKey(
            referencesDao = InvestigationDao.class,
            referencesColumn = "investigation_unique_identifier",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "detective_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    @Index
    UUID getDetectiveUniqueIdentifier();

    /**
     * The detective's progress on this investigation.
     * <p>
     * This value represents how much progress the detective has made in solving the case.
     */
    @Column(name = "progress", nullable = false, type = SqlType.INT)
    int getProgress();
}

