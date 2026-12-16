package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.DtoMutable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface Clue<ClueDataType extends ClueDto> extends DtoMutable<ClueDataType> {

    @NotNull UUID uniqueIdentifier();

    @NotNull KeyedDescribable keyedDescribable();

    @NotNull Location location();

    @NotNull UUID investigationUniqueIdentifier();
}
