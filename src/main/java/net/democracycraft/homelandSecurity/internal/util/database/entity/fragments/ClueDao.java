package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;

import java.util.UUID;

/**
 * Base DAO fragment for any clue-like record.
 * <p>
 * Intentionally NOT annotated with {@link Table}. This interface is meant to be inherited by
 * concrete table DAOs.
 */
public interface ClueDao extends Dao, KeyedDescribableDao {

    @Column(name = "uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index(unique = true)
    UUID getUniqueIdentifier();

    @Column(name = "clue_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    String getClueType();

    @Column(name = "world_uuid", type = SqlType.VARCHAR, length = 36, nullable = true)
    UUID getWorldUniqueIdentifier();

    @Column(name = "x", type = SqlType.DOUBLE, nullable = true)
    Double getX();

    @Column(name = "y", type = SqlType.DOUBLE, nullable = true)
    Double getY();

    @Column(name = "z", type = SqlType.DOUBLE, nullable = true)
    Double getZ();

    @Column(name = "yaw", type = SqlType.FLOAT, nullable = true)
    Float getYaw();

    @Column(name = "pitch", type = SqlType.FLOAT, nullable = true)
    Float getPitch();

    /**
     * For clues tied directly to an owning entity (common join key), but not all clue types have this.
     * Kept here as an optional convenience; leaf DAOs can ignore it.
     */
    @Column(name = "owner_uuid", type = SqlType.VARCHAR, length = 36, nullable = true)
    @Index
    UUID getOwnerUniqueIdentifier();
}
