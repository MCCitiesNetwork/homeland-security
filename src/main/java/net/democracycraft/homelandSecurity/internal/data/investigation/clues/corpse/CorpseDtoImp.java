package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseKeyedDescribables;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.ClueDtoImp;

import java.util.UUID;

public abstract class CorpseDtoImp extends ClueDtoImp implements CorpseDto {

    private final TimestampDto timeOfDeath;

    public CorpseDtoImp(UUID uniqueIdentifier, TimestampDto timeOfDeath, LocationDto location, UUID investigationUniqueIdentifier){
        super(uniqueIdentifier,CorpseKeyedDescribables.defaultCorpseKeyedDescribable(), location, investigationUniqueIdentifier);
        this.timeOfDeath = timeOfDeath;
    }

    @Override
    public TimestampDto getTimeOfDeath() {
        return timeOfDeath;
    }

    @Override
    public LocationDto getLocation() {
        return super.location();
    }
}
