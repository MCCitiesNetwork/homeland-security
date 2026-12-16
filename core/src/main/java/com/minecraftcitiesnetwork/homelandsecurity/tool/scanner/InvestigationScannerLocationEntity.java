package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code InvestigationScannerLocation}: the block an investigation scanner stands on.
 * <p>
 * Every column is {@code NOT NULL} since V11, so a row always has a position and a world.
 */
public record InvestigationScannerLocationEntity(
        @NotNull UUID uniqueIdentifier,
        int xCoordinate,
        int yCoordinate,
        int zCoordinate,
        @NotNull UUID worldUniqueIdentifier
) {
}
