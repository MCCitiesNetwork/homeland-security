package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link Clue} types.
 */
public abstract class ClueImp<ClueDataType extends ClueDto> implements Clue<ClueDataType> {

    protected final @NotNull UUID uniqueIdentifier;
    protected final @NotNull KeyedDescribable keyedDescribable;
    protected final @NotNull Location location;
    protected final @NotNull UUID investigationUniqueIdentifier;

    protected ClueImp(@NotNull UUID uniqueIdentifier, @NotNull KeyedDescribable keyedDescribable, @NotNull Location location,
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
    public @NotNull KeyedDescribable keyedDescribable() {
        return keyedDescribable;
    }

    @Override
    public @NotNull Location location() {
        return location;
    }

    @Override
    public abstract @NotNull ClueDataType toDto();

    @Override
    public @NotNull UUID investigationUniqueIdentifier() {
        return investigationUniqueIdentifier;
    }
}
