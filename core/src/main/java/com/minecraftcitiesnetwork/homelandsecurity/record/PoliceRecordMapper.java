package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * {@code PoliceRecord}.
 */
public interface PoliceRecordMapper {

    /** Writes the record, replacing the one already stored for the player. */
    void upsert(@NotNull PoliceRecordEntity entity);

    @NotNull Optional<PoliceRecordEntity> select(@NotNull UUID player);
}
