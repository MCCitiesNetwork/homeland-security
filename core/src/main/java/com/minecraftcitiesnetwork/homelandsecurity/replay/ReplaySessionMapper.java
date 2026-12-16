package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The {@code ReplaySession} table, one row per viewer.
 */
public interface ReplaySessionMapper {

    /** Inserts the session, or overwrites every column of the one this viewer already has. */
    void upsert(@NotNull ReplaySessionEntity entity);

    @NotNull Optional<ReplaySessionEntity> selectByViewer(@NotNull UUID viewer);

    void deleteByViewer(@NotNull UUID viewer);
}
