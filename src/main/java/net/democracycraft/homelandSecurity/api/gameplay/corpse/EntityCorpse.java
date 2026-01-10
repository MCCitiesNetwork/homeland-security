package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import org.bukkit.entity.EntityType;

import java.util.UUID;

public interface EntityCorpse<EntityCorpseDataType extends EntityCorpseDto> extends Corpse<EntityCorpseDataType> {

    EntityType getEntityType();

    UUID getEntityUniqueIdentifier();
}
