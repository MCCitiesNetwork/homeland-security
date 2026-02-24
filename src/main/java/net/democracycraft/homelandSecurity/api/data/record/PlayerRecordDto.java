package net.democracycraft.homelandSecurity.api.data.record;

import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base DTO for player records.
 */
public interface PlayerRecordDto extends Dto {

    /**
     * Gets the UUID of the player who owns this record.
     *
     * @return the owner's UUID
     */
    @NotNull UUID ownerUniqueIdentifier();

    /**
     * Gets the timestamp when this record was created.
     *
     * @return creation timestamp in epoch milliseconds
     */
    long createdAtEpochMs();
}

