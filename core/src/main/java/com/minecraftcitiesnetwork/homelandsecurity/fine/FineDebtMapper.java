package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code FineDebt}.
 */
public interface FineDebtMapper {

    @NotNull List<FineDebtEntity> selectUnsettled();

    @NotNull List<FineDebtEntity> selectByJailing(@NotNull UUID jailChangeUuid);

    /** Writes the whole row. A row already stored under its key has every column replaced. */
    void upsert(@NotNull FineDebtEntity entity);
}
