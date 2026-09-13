package net.democracycraft.homelandSecurity.internal.data.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.OwnedClueDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for owned clues.
 */
public abstract class OwnedClueDtoImp extends ClueDtoImp implements OwnedClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID clueOwnerUniqueIdentifier;

    public OwnedClueDtoImp(@NotNull UUID uniqueIdentifier,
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
