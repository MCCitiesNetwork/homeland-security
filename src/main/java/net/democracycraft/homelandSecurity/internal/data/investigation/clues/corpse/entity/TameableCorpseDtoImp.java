package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class TameableCorpseDtoImp extends EntityCorpseDtoImp implements TameableCorpseDto {

    private final UUID tameableOwnerUniqueIdentifier;
    private final String petSerializedComponentName;
    private final String collarColor;

    public TameableCorpseDtoImp(UUID investigationUniqueIdentifier, UUID tameableOwnerUniqueIdentifier, UUID uniqueIdentifier, TimestampDto timeOfDeath, LocationDto location, UUID entityUniqueIdentifier, String entityType, String petSerializedComponentName, String collarColor) {
        super(uniqueIdentifier, timeOfDeath, location, entityUniqueIdentifier, entityType, investigationUniqueIdentifier);
        this.tameableOwnerUniqueIdentifier = tameableOwnerUniqueIdentifier;
        this.petSerializedComponentName = petSerializedComponentName;
        this.collarColor = collarColor;
    }

    @Override
    public @NotNull UUID getTameableOwnerUniqueIdentifier() {
        return tameableOwnerUniqueIdentifier;
    }

    @Override
    public @NotNull String getPetSerializedComponentName() {
        return petSerializedComponentName;
    }

    @Override
    public @NotNull String getCollarColor() {
        return collarColor;
    }
}
