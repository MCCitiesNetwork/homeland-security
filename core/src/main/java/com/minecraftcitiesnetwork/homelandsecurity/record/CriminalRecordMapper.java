package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code CriminalRecord}.
 */
public interface CriminalRecordMapper {

    /** Writes the record, replacing the one already stored for the player. */
    void upsert(@NotNull CriminalRecordEntity entity);

    @NotNull Optional<CriminalRecordEntity> select(@NotNull UUID player);

    /** Every record whose stored wanted level is above zero. */
    @NotNull List<CriminalRecordEntity> selectWanted();
}
