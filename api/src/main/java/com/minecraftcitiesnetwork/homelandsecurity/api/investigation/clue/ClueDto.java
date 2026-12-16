package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base DTO for any clue.
 */
public interface ClueDto extends Dto {

    @NotNull UUID uniqueIdentifier();

    @NotNull KeyedDescribableDto keyedDescribable();

    @NotNull LocationDto location();

    @NotNull UUID investigationUniqueIdentifier();
}
