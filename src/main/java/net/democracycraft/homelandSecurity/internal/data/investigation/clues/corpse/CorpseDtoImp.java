package net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseKeyedDescribables;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.OwnedClueDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.io.Serial;
import java.util.UUID;

public abstract class CorpseDtoImp extends OwnedClueDtoImp implements CorpseDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final TimestampDto timeOfDeath;

    public CorpseDtoImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier
    ){
        super(
                uniqueIdentifier,
                ownerUniqueIdentifier,
                CorpseKeyedDescribables.defaultCorpseKeyedDescribable(),
                location,
                investigationUniqueIdentifier
        );
        this.timeOfDeath = timeOfDeath;
    }

    public CorpseDtoImp(
            @NotNull UUID uniqueIdentifier,
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull TimestampDto timeOfDeath,
            @NotNull LocationDto location,
            @NotNull UUID investigationUniqueIdentifier,
            @Nullable KeyedDescribableDto keyedDescribable
    ){
        super(uniqueIdentifier, ownerUniqueIdentifier, keyedDescribable != null ? keyedDescribable : CorpseKeyedDescribables.defaultCorpseKeyedDescribable(), location, investigationUniqueIdentifier);
        this.timeOfDeath = timeOfDeath;
    }

    @Override
    public @NonNull TimestampDto getTimeOfDeath() {
        return timeOfDeath;
    }

    @Override
    public @NonNull LocationDto getLocation() {
        return super.location();
    }
}
