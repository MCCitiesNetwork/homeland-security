package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Base implementation for {@link Clue} types.
 */
public abstract class ClueImp<ClueDataType extends ClueDto> implements Clue<ClueDataType> {

    protected final UUID uniqueIdentifier;
    protected final KeyedDescribable keyedDescribable;
    protected final Location location;
    protected final UUID investigationUniqueIdentifier;

    protected ClueImp(@NotNull UUID uniqueIdentifier, @NotNull KeyedDescribable keyedDescribable, @NotNull Location location, @NotNull UUID investigationUniqueIdentifier) {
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
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }

    @Override
    public @NotNull Location getLocation() {
        return location;
    }

    @Override
    public abstract @NotNull ClueDataType toDto();

    @Override
    public @NotNull UUID getInvestigationUniqueIdentifier() {
        return investigationUniqueIdentifier;
    }
}
