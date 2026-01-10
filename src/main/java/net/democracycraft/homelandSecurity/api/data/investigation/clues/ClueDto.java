package net.democracycraft.homelandSecurity.api.data.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;

import java.util.UUID;

/**
 * Base DTO for any clue.
 */
public interface ClueDto extends Dto {

    UUID getUniqueIdentifier();

    KeyedDescribableDto keyedDescribable();

    LocationDto location();

    UUID investigationUniqueIdentifier();
}
