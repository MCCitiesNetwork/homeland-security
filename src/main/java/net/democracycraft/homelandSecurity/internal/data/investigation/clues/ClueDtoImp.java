package net.democracycraft.homelandSecurity.internal.data.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable DTO implementation for base clues.
 */
public abstract class ClueDtoImp implements ClueDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID uniqueIdentifier;
    private final KeyedDescribableDto keyedDescribable;
    private final LocationDto location;
    private final UUID investigationUniqueIdentifier;

    public ClueDtoImp(@NotNull UUID uniqueIdentifier,
                      @NotNull KeyedDescribableDto keyedDescribable,
                      @NotNull LocationDto location,
                      @NotNull UUID investigationUniqueIdentifier) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.keyedDescribable = Objects.requireNonNull(keyedDescribable, "keyedDescribable");
        this.location = Objects.requireNonNull(location, "location");
        this.investigationUniqueIdentifier = Objects.requireNonNull(investigationUniqueIdentifier, "investigationUniqueIdentifier");
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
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
