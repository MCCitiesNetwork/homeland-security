package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

public abstract class RecordedEntityCorpse extends RecordedCorpse implements EntityCorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID entityUniqueIdentifier;
    private final @NotNull String entityType;

    public RecordedEntityCorpse(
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

    public RecordedEntityCorpse(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID entityUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull String entityType,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull KeyedDescribableDto keyedDescribable
    ) {
        super(uniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location, investigationUniqueIdentifier, keyedDescribable);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public RecordedEntityCorpse(
            @NotNull UUID entityUniqueIdentifier,
            @NotNull String entityType,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier
    ) {
        super(UUID.randomUUID(), entityUniqueIdentifier, TimestampDto.now(), location, investigationUniqueIdentifier);
        this.entityUniqueIdentifier = entityUniqueIdentifier;
        this.entityType = entityType;
    }

    public RecordedEntityCorpse(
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
    public @NotNull UUID entityUniqueIdentifier(){
        return entityUniqueIdentifier;
    }

    @Override
    public @NotNull String entityType(){
        return entityType;
    }


}
