package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code InvestigationScannerLocation}.
 */
public interface InvestigationScannerLocationMapper {

    void insert(@NotNull InvestigationScannerLocationEntity entity);

    @NotNull List<InvestigationScannerLocationEntity> selectAll();

    /**
     * Deletes one scanner standing on this block. Registering refuses a block that already has one,
     * so there is never more than one to choose between.
     */
    int deleteAt(@NotNull UUID world, int x, int y, int z);
}
