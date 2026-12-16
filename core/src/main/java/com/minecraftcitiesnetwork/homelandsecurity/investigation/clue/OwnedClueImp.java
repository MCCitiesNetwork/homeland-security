package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.OwnedClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.OwnedClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link OwnedClue} types.
 */
public abstract class OwnedClueImp<ClueDataType extends OwnedClueDto>
        extends ClueImp<ClueDataType>
        implements OwnedClue<ClueDataType> {

    private final @NotNull UUID clueOwnerUniqueIdentifier;

    protected OwnedClueImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull KeyedDescribable keyedDescribable,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
            ) {
        super(uniqueIdentifier, keyedDescribable, location, investigationUniqueIdentifier);
        this.clueOwnerUniqueIdentifier = Objects.requireNonNull(clueOwnerUniqueIdentifier, "clueOwnerUniqueIdentifier");
    }

    @Override
    public @NotNull UUID clueOwnerUniqueIdentifier() {
        return clueOwnerUniqueIdentifier;
    }
}
