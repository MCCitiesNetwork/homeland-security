package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.TameableCorpseDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface TameableCorpseDto extends EntityCorpseDto {

    @NotNull UUID getTameableOwnerUniqueIdentifier();

    @NotNull String getPetSerializedComponentName(); // Serialized component, should deserialize for use

    @NotNull String getCollarColor(); // set to NONE if pet has no

    @Contract("_, _, _, _, _, _, _, _, _ -> new")
    static @NotNull TameableCorpseDto of(UUID investigationUniqueIdentifier,
                                         UUID tameableOwnerUniqueIdentifier,
                                         UUID uniqueIdentifier,
                                         TimestampDto timeOfDeath,
                                         LocationDto location,
                                         UUID entityUniqueIdentifier,
                                         String entityType,
                                         String petSerializedComponentName,
                                         String collarColor) {
        return new TameableCorpseDtoImp(investigationUniqueIdentifier,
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
