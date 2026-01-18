package net.democracycraft.homelandSecurity.api.data.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base DTO for any clue.
 */
public interface ClueDto extends Dto {

    @NotNull UUID getUniqueIdentifier();

    @NotNull KeyedDescribableDto keyedDescribable();

    @NotNull LocationDto location();

    @NotNull UUID investigationUniqueIdentifier();
}
