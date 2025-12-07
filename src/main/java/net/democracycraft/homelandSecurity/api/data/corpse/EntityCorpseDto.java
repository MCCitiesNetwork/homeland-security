package net.democracycraft.homelandSecurity.api.data.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.src.data.corpse.EntityCorpseDtoImp;
import org.bukkit.entity.Entity;

import java.util.UUID;

public interface EntityCorpseDto extends CorpseDto {

    UUID getEntityUniqueIdentifier();

    String getEntityType();

    static EntityCorpseDto of(Entity entity) {
        return new EntityCorpseDtoImp(entity);
    }

    static EntityCorpseDto of(UUID entityUniqueIdentifier, String entityType, LocationDto location) {
        return new EntityCorpseDtoImp(entityUniqueIdentifier,entityType, location);
    }
}
