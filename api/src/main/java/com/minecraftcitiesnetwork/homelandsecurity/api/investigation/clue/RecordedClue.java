package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for base clues.
 */
public abstract class RecordedClue implements ClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID uniqueIdentifier;
    private final @NotNull KeyedDescribableDto keyedDescribable;
    private final @NotNull LocationDto location;
    private final @NotNull UUID investigationUniqueIdentifier;

    public RecordedClue(@NotNull UUID uniqueIdentifier,
                      @NotNull KeyedDescribableDto keyedDescribable,
                      @NotNull LocationDto location,
                      @NotNull UUID investigationUniqueIdentifier) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.keyedDescribable = Objects.requireNonNull(keyedDescribable, "keyedDescribable");
        this.location = Objects.requireNonNull(location, "location");
        this.investigationUniqueIdentifier = Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier");
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull KeyedDescribableDto keyedDescribable() {
        return keyedDescribable;
    }

    @Override
    public @NotNull LocationDto location() {
        return location;
    }

    @Override
    public @NotNull UUID investigationUniqueIdentifier() {
        return investigationUniqueIdentifier;
    }
}
