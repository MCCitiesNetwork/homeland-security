package net.democracycraft.homelandSecurity.api.data.record;

import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * DTO for a wanted level history entry.
 * <p>
 * Records when a criminal was captured, at what wanted level,
 * and by which officer.
 */
public interface WantedLevelHistoryEntryDto extends Dto {

    /**
     * Gets the UUID of the criminal who was captured.
     *
     * @return the criminal's UUID
     */
    @NotNull UUID criminalUniqueIdentifier();

    /**
     * Gets the timestamp when the capture occurred.
     *
     * @return capture timestamp in epoch milliseconds
     */
    long capturedAtEpochMs();

    /**
     * Gets the wanted level at the time of capture.
     *
     * @return the wanted level when captured
     */
    int wantedLevelAtCapture();

    /**
     * Gets the UUID of the officer who made the capture.
     *
     * @return the capturing officer's UUID
     */
    @NotNull UUID capturedByUniqueIdentifier();
}
