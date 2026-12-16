package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.RecordedOwnedClue;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for item clues.
 */
public class ItemClueDtoImp extends RecordedOwnedClue implements ItemClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte @NotNull [] itemBytes;

    public ItemClueDtoImp(@NotNull UUID uniqueIdentifier,
                          @NotNull UUID clueOwnerUniqueIdentifier,
                          @NotNull KeyedDescribableDto keyedDescribable,
                          @NotNull LocationDto location,
                          byte @NotNull [] itemBytes,
                          @NotNull UUID investigationUniqueIdentifier) {
        super(uniqueIdentifier, clueOwnerUniqueIdentifier, keyedDescribable, location, investigationUniqueIdentifier);
        this.itemBytes = Objects.requireNonNull(itemBytes, "itemBytes").clone();
    }

    @Override
    public byte @NotNull [] itemBytes() {
        return itemBytes.clone();
    }
}
