package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface EntityCorpseDto extends CorpseDto {

    @NotNull UUID entityUniqueIdentifier();

    @NotNull String entityType();
}
