package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.OwnedClueDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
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

    private final UUID clueOwnerUniqueIdentifier;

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
    public @NotNull UUID getClueOwnerUniqueIdentifier() {
        return clueOwnerUniqueIdentifier;
    }
}
