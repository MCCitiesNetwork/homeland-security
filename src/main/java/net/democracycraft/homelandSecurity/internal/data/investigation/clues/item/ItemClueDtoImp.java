package net.democracycraft.homelandSecurity.internal.data.investigation.clues.item;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.OwnedClueDtoImp;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for item clues.
 */
public class ItemClueDtoImp extends OwnedClueDtoImp implements ItemClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte[] itemBytes;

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
