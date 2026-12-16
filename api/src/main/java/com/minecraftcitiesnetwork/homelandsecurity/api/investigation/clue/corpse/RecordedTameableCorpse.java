package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

public class RecordedTameableCorpse extends RecordedEntityCorpse implements TameableCorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID tameableOwnerUniqueIdentifier;
    private final @NotNull String petSerializedComponentName;
    private final @NotNull String collarColor;

    public RecordedTameableCorpse(@NotNull UUID investigationUniqueIdentifier, @NotNull UUID tameableOwnerUniqueIdentifier,
            @NotNull UUID uniqueIdentifier, @NotNull TimestampDto timeOfDeath, @NotNull LocationDto location,
            @NotNull UUID entityUniqueIdentifier, @NotNull String entityType, @NotNull String petSerializedComponentName,
            @NotNull String collarColor) {
        super(uniqueIdentifier, entityUniqueIdentifier, timeOfDeath, location, entityType, investigationUniqueIdentifier);
        this.tameableOwnerUniqueIdentifier = tameableOwnerUniqueIdentifier;
        this.petSerializedComponentName = petSerializedComponentName;
        this.collarColor = collarColor;
    }

    @Override
    public @NotNull UUID tameableOwnerUniqueIdentifier() {
        return tameableOwnerUniqueIdentifier;
    }

    @Override
    public @NotNull String petSerializedComponentName() {
        return petSerializedComponentName;
    }

    @Override
    public @NotNull String collarColor() {
        return collarColor;
    }
}
