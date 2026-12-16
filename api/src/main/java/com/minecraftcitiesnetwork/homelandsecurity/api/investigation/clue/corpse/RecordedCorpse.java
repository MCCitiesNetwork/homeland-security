package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.RecordedOwnedClue;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

public abstract class RecordedCorpse extends RecordedOwnedClue implements CorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull TimestampDto timeOfDeath;

    public RecordedCorpse(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier
    ){
        super(
                uniqueIdentifier,
                ownerUniqueIdentifier,
                CorpseKeyedDescribables.defaultCorpseKeyedDescribable(),
                location,
                investigationUniqueIdentifier
        );
        this.timeOfDeath = timeOfDeath;
    }

    public RecordedCorpse(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull KeyedDescribableDto keyedDescribable
    ){
        super(uniqueIdentifier, ownerUniqueIdentifier, keyedDescribable,
                location, investigationUniqueIdentifier);
        this.timeOfDeath = timeOfDeath;
    }

    @Override
    public @NotNull TimestampDto timeOfDeath() {
        return timeOfDeath;
    }
}
