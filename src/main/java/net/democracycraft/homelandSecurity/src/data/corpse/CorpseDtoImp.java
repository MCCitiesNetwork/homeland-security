package net.democracycraft.homelandSecurity.src.data.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.corpse.CorpseDto;

import java.util.UUID;

public abstract class CorpseDtoImp implements CorpseDto {

    private final UUID uniqueIdentifier;
    private final TimestampDto timeOfDeath;
    private final LocationDto location;

    public CorpseDtoImp(UUID uniqueIdentifier, TimestampDto timeOfDeath, LocationDto location){
        this.uniqueIdentifier = uniqueIdentifier;
        this.timeOfDeath = timeOfDeath;
        this.location = location;
    }

    @Override
    public UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public TimestampDto getTimeOfDeath() {
        return timeOfDeath;
    }

    @Override
    public LocationDto getLocation() {
        return location;
    }
}
