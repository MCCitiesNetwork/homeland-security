package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One row of {@code investigation_scanner_locations}: the block an investigation scanner stands on.
 */
public record InvestigationScannerLocationRow(
        @NotNull UUID uniqueIdentifier,
        int xCoordinate,
        int yCoordinate,
        int zCoordinate,
        @NotNull UUID worldUniqueIdentifier
) {
}
