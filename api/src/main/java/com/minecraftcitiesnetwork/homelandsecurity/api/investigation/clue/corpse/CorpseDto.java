package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.OwnedClueDto;
import org.jetbrains.annotations.NotNull;

public interface CorpseDto extends OwnedClueDto {

    @NotNull TimestampDto timeOfDeath();

    /**
     * Default corpse describable.
     * <p>
     * Implementations can override this to provide more specific keys/text.
     */
    @Override
    default @NotNull KeyedDescribableDto keyedDescribable() {
        return CorpseKeyedDescribables.defaultCorpseKeyedDescribable();
    }
}
