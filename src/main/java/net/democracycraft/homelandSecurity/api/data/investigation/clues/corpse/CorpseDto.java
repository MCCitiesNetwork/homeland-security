package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.OwnedClueDto;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public interface CorpseDto extends OwnedClueDto {

    @NotNull TimestampDto getTimeOfDeath();

    @NotNull LocationDto getLocation();

    /** Bridge for {@link ClueDto#location()}. */
    @Override
    default @NonNull LocationDto location() {
        return getLocation();
    }

    /**
     * Default corpse describable.
     * <p>
     * Implementations can override this to provide more specific keys/text.
     */
    @Override
    default @NonNull KeyedDescribableDto keyedDescribable() {
        return net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseKeyedDescribables.defaultCorpseKeyedDescribable();
    }
}
