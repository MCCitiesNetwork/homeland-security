package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;

import java.util.UUID;

/**
 * DAO for storing detective assignments to investigations.
 * <p>
 * Stores the detective's UUID, their progress on the investigation, and links to the parent investigation.
 * When an investigation is deleted, all detective assignments are cascade deleted.
 * <p>
 * This is a join table: a detective may hold several investigations at once, up to
 * {@code max-active-investigations-per-detective}. The key is therefore the assignment itself rather
 * than the detective, who would otherwise be limited to a single row across the whole table.
 * Uniqueness of the (investigation, detective) pair is enforced by
 * {@code DetectivesModule}, since a multi-column unique index cannot be declared here.
 */
@Table("investigation_detectives")
public interface InvestigationDetectiveDao {

    /**
     * Identity of a single assignment. Generated when the assignment is first persisted.
     */
    @Column(name = "assignment_unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getAssignmentUniqueIdentifier();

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

