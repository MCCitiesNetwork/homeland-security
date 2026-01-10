package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;

import java.util.UUID;

/**
 * DAO fragment for entity-backed corpse clues.
 */
public interface EntityCorpseClueDao extends CorpseClueDao {

    @Column(name = "entity_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index
    UUID getEntityUniqueIdentifier();

    @Column(name = "entity_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    @Index
    String getEntityType();
}
