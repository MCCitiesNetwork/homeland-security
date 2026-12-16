package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface TameableCorpseDto extends EntityCorpseDto {

    @NotNull UUID tameableOwnerUniqueIdentifier();

    @NotNull String petSerializedComponentName(); // Serialized component, should deserialize for use

    @NotNull String collarColor(); // set to NONE if pet has no

    @Contract("_, _, _, _, _, _, _, _, _ -> new")
    static @NotNull TameableCorpseDto of(@NotNull UUID investigationUniqueIdentifier,
                                         @NotNull UUID tameableOwnerUniqueIdentifier,
                                         @NotNull UUID uniqueIdentifier,
                                         @NotNull TimestampDto timeOfDeath,
                                         @NotNull LocationDto location,
                                         @NotNull UUID entityUniqueIdentifier,
                                         @NotNull String entityType,
                                         @NotNull String petSerializedComponentName,
                                         @NotNull String collarColor) {
        return new RecordedTameableCorpse(investigationUniqueIdentifier,
                                        tameableOwnerUniqueIdentifier,
                                        uniqueIdentifier,
                                        timeOfDeath,
                                        location,
                                        entityUniqueIdentifier,
                                        entityType,
                                        petSerializedComponentName,
                                        collarColor);
    }
}
