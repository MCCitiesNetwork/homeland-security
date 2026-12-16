package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code PlayerKillPair}.
 */
public interface PlayerKillPairMapper {

    @NotNull List<PlayerKillPairEntity> selectAll();

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    void upsert(@NotNull PlayerKillPairEntity entity);

    int delete(@NotNull UUID pairUuid);
}
