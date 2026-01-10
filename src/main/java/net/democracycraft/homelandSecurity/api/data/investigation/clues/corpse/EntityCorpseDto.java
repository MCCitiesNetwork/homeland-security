package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import java.util.UUID;

public interface EntityCorpseDto extends CorpseDto {

    UUID getEntityUniqueIdentifier();

    String getEntityType();
}
