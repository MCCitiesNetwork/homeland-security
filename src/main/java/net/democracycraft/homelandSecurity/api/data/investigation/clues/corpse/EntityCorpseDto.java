package net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface EntityCorpseDto extends CorpseDto {

    @NotNull UUID getEntityUniqueIdentifier();

    @NotNull String getEntityType();
}
