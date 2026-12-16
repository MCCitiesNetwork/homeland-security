package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads and writes {@code FugitiveStatus}.
 */
public interface FugitiveStatusMapper {

    @NotNull Optional<FugitiveStatusEntity> select(@NotNull UUID player);

    /** Writes the whole row. A row already stored for the player has every column replaced. */
    void upsert(@NotNull FugitiveStatusEntity entity);
}
