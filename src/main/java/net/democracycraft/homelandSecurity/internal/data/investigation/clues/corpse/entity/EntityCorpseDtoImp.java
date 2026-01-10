package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.CorpseDtoImp;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public abstract class EntityCorpseDtoImp extends CorpseDtoImp implements EntityCorpseDto {

    private final UUID entityUniqueIdentifier;
    private final String entityType;

    public EntityCorpseDtoImp(UUID uniqueIdentifier, TimestampDto timeOfDeath, LocationDto location, UUID entityUniqueIdentifier, String entityType, UUID investigationUniqueIdentifier) {
        super(uniqueIdentifier, timeOfDeath, location, investigationUniqueIdentifier);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(UUID entityUniqueIdentifier, String entityType, LocationDto location, UUID investigationUniqueIdentifier) {
        super(UUID.randomUUID(), TimestampDto.now(), location,investigationUniqueIdentifier);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(@NotNull Entity entity, UUID investigationUniqueIdentifier) {
        super(UUID.randomUUID(), TimestampDto.now(), LocationDto.of(entity.getLocation()),investigationUniqueIdentifier);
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
