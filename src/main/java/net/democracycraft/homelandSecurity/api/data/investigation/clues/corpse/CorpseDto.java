package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;

import java.util.UUID;

public interface CorpseDto extends ClueDto {

    TimestampDto getTimeOfDeath();

    LocationDto getLocation();

    /** Bridge for {@link ClueDto#location()}. */
    @Override
    default LocationDto location() {
        return getLocation();
    }

    /**
     * Default corpse describable.
     * <p>
     * Implementations can override this to provide more specific keys/text.
     */
    @Override
    default KeyedDescribableDto keyedDescribable() {
        return net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseKeyedDescribables.defaultCorpseKeyedDescribable();
    }
}
