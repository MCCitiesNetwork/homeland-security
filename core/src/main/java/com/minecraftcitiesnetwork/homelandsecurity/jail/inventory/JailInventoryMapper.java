package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads and writes {@code JailInventory}.
 */
public interface JailInventoryMapper {

    @NotNull Optional<JailInventoryEntity> select(@NotNull UUID player);

    /** Writes the whole row. A row already stored for the prisoner has every column replaced. */
    void upsert(@NotNull JailInventoryEntity entity);

    /** @return how many rows went, which is what claims the belongings: one, or none */
    int delete(@NotNull UUID player);
}
