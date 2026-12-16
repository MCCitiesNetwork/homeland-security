package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code PlayerKillTotal}.
 */
public interface PlayerKillTotalMapper {

    @NotNull List<PlayerKillTotalEntity> selectAll();

    /** Writes the whole row. A row already stored for the killer has every column replaced. */
    void upsert(@NotNull PlayerKillTotalEntity entity);

    int delete(@NotNull UUID killer);
}
