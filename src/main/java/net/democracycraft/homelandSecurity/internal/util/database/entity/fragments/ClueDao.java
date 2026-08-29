package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.*;

import java.util.UUID;

/**
 * Base DAO fragment for any clue-like record.
 * <p>
 * Intentionally not annotated with {@link Table}. This interface is meant to be inherited by
 * concrete table DAOs.
 */
public interface ClueDao extends KeyedDescribableDao {
    @Column(name = "investigation_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @ForeignKey(
            referencesDao = InvestigationDao.class,
            referencesColumn = "investigation_unique_identifier",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "clue_unique_identifier", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index(unique = true)
    @PrimaryKey
    UUID getUniqueIdentifier();

    @Column(name = "clue_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    String getClueType();

    @Column(name = "world_unique_identifier", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getWorldUniqueIdentifier();

    @Column(name = "clue_x_location", type = SqlType.DOUBLE, nullable = false)
    Double getX();

    @Column(name = "clue_y_location", type = SqlType.DOUBLE, nullable = false)
    Double getY();

    @Column(name = "clue_z_location", type = SqlType.DOUBLE, nullable = false)
    Double getZ();

    @Column(name = "clue_yaw", type = SqlType.FLOAT, nullable = false)
    Float getYaw();

    @Column(name = "clue_pitch", type = SqlType.FLOAT, nullable = false)
    Float getPitch();

    /**
     * For clues tied directly to an owning entity (common join key), but not all clue types have this.
     * Kept here as an optional convenience; leaf DAOs can ignore it.
     */
    @Column(name = "owner_entity_unique_identifier", type = SqlType.VARCHAR, length = 36, nullable = true)
    @Index
    UUID getOwnerUniqueIdentifier();
}
