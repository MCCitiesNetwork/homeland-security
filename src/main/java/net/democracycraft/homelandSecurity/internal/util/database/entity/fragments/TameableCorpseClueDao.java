package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;

/**
 * DAO fragment for tameable corpses.
 */
public interface TameableCorpseClueDao extends EntityCorpseClueDao {

    @Column(name = "tameable_owner_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index
    String getTameableOwnerUuid();

    @Column(name = "pet_serialized_component_name", type = SqlType.TEXT, nullable = false)
    String getPetSerializedComponentName();

    @Column(name = "collar_color", type = SqlType.VARCHAR, length = 32, nullable = false)
    String getCollarColor();
}
