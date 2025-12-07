package net.democracycraft.homelandSecurity.src.data.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.corpse.EntityCorpseDto;
import org.bukkit.entity.Entity;

import java.util.UUID;

public class EntityCorpseDtoImp extends CorpseDtoImp implements EntityCorpseDto {

    private final UUID entityUniqueIdentifier;
    private final String entityType;

    public EntityCorpseDtoImp(UUID uniqueIdentifier, TimestampDto timeOfDeath, LocationDto location, UUID entityUniqueIdentifier, String entityType) {
        super(uniqueIdentifier, timeOfDeath, location);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(UUID entityUniqueIdentifier, String entityType, LocationDto location) {
        super(UUID.randomUUID(), TimestampDto.now(), location);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(Entity entity) {
        super(UUID.randomUUID(), TimestampDto.now(), LocationDto.of(entity.getLocation()));
        this.entityUniqueIdentifier = entity.getUniqueId();
        this.entityType = entity.getType().name();
    }

    @Override
    public UUID getEntityUniqueIdentifier(){
        return entityUniqueIdentifier;
    }

    @Override
    public String getEntityType(){
        return entityType;
    }


}
