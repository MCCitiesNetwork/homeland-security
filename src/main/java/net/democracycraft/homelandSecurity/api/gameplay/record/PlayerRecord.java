package net.democracycraft.homelandSecurity.api.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.record.PlayerRecordDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base interface for player records.
 */
public interface PlayerRecord extends DtoMutable<PlayerRecordDto> {

    /**
     * Gets the UUID of the player who owns this record.
     *
     * @return the owner's UUID
     */
    @NotNull UUID getOwnerUniqueIdentifier();

    /**
     * Gets the timestamp when this record was created.
     *
     * @return creation timestamp in epoch milliseconds
     */
    long getCreatedAtEpochMs();
}

