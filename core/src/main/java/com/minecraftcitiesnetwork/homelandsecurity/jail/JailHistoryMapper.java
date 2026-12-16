package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code JailHistory}.
 */
public interface JailHistoryMapper {

    @NotNull List<JailHistoryEntity> selectAll();

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    void upsert(@NotNull JailHistoryEntity entity);

    /** Writes only the three columns that change while a sentence is served. */
    int updateServing(@NotNull UUID changeUuid,
                      long remainingMs,
                      long checkpointAtEpochMs,
                      boolean serving);

    int delete(@NotNull UUID changeUuid);
}
