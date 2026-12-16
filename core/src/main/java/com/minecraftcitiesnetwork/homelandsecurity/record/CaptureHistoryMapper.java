package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code CaptureHistory}.
 */
public interface CaptureHistoryMapper {

    /** Writes the capture, replacing every column of one already stored under its id. */
    void upsert(@NotNull CaptureHistoryEntity entity);

    @NotNull List<CaptureHistoryEntity> selectByCriminal(@NotNull UUID criminal);

    int delete(@NotNull UUID capture);
}
