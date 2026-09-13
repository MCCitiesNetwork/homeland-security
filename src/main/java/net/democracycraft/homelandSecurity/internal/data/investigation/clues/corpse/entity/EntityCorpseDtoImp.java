package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.CorpseDtoImp;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.UUID;

public abstract class EntityCorpseDtoImp extends CorpseDtoImp implements EntityCorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID entityUniqueIdentifier;
    private final String entityType;

    public EntityCorpseDtoImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull String entityType,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        super(uniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location, investigationUniqueIdentifier);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull String entityType,
            @NotNull UUID investigationUniqueIdentifier,
            @Nullable KeyedDescribableDto keyedDescribable
    ) {
        super(uniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location, investigationUniqueIdentifier, keyedDescribable);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String entityType,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        super(UUID.randomUUID(), entityUniqueIdentifier, TimestampDto.now(), location, investigationUniqueIdentifier);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public EntityCorpseDtoImp(
            @NotNull Entity entity,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier
    ) {
        super(
                UUID.randomUUID(),
                entityUniqueIdentifier,
                TimestampDto.now(),
                LocationDto.of(entity.getLocation()),
                investigationUniqueIdentifier
        );
        this.entityUniqueIdentifier = entity.getUniqueId();
        this.entityType = entity.getType().name();
    }

    @Override
    public @NotNull UUID getEntityUniqueIdentifier(){
        return entityUniqueIdentifier;
    }

    @Override
    public @NotNull String getEntityType(){
        return entityType;
    }


}
