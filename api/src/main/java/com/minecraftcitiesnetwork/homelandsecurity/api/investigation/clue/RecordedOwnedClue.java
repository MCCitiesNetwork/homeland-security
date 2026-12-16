package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for owned clues.
 */
public abstract class RecordedOwnedClue extends RecordedClue implements OwnedClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID clueOwnerUniqueIdentifier;

    public RecordedOwnedClue(@NotNull UUID uniqueIdentifier,
                           @NotNull UUID clueOwnerUniqueIdentifier,
                           @NotNull KeyedDescribableDto keyedDescribable,
                           @NotNull LocationDto location,
                           @NotNull UUID investigationUniqueIdentifier) {
        super(uniqueIdentifier, keyedDescribable, location, investigationUniqueIdentifier);
        this.clueOwnerUniqueIdentifier = Objects.requireNonNull(clueOwnerUniqueIdentifier, "clueOwnerUniqueIdentifier");
    }

    @Override
    public @NotNull UUID clueOwnerUniqueIdentifier() {
        return clueOwnerUniqueIdentifier;
    }
}
