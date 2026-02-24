package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.Index;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;

import java.util.UUID;

/**
 * DAO fragment for entity-backed corpse clues.
 */
public interface EntityCorpseClueDao extends CorpseClueDao {

    @Column(name = "entity_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getEntityUniqueIdentifier();

    @Column(name = "entity_type", nullable = false, type = SqlType.VARCHAR, length = 64)
    @Index
    String getEntityType();
}
