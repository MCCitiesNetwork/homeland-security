package net.democracycraft.homelandSecurity.api.data.corpse;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;

import java.util.UUID;

public interface CorpseDto extends Dto {

    UUID getUniqueIdentifier();

    TimestampDto getTimeOfDeath();

    LocationDto getLocation();
}

