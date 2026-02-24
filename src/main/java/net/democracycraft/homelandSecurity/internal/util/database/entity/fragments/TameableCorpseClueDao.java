package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.Index;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;
import net.democracycraft.democracyLib.api.database.annotations.Table;

/**
 * DAO fragment for tameable corpses.
 */
@Table("tameable_corpse_clues")
public interface TameableCorpseClueDao extends EntityCorpseClueDao {

    @Column(name = "tameable_owner_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    String getTameableOwnerUniqueIdentifier();

    @Column(name = "pet_serialized_component_name", nullable = false, type = SqlType.VARCHAR, length = 128)
    String getPetSerializedComponentName();

    @Column(name = "collar_color", nullable = false, type = SqlType.VARCHAR, length = 32)
    String getCollarColor();
}
