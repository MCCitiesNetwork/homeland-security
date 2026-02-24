package net.democracycraft.homelandSecurity.api.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.CriminalRecordDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * Represents a criminal record for a player.
 * <p>
 * Tracks the player's involvement as a perpetrator in investigations
 * and their current wanted level.
 */
public interface CriminalRecord extends PlayerRecord {

    /**
     * Gets completed investigations where this player was a perpetrator.
     * <p>
     * Only returns investigations with COMPLETED status.
     * Incomplete investigations don't count against a player's record.
     * This is derived from InvestigationManager at runtime.
     *
     * @return collection of completed investigations
     */
    @NotNull Collection<Investigation<?, ?>> getInvolvedInvestigations();

    /**
     * Gets the current wanted level.
     *
     * @return the wanted level (0 or higher)
     */
    int getWantedLevel();

    /**
     * Adds to the wanted level.
     *
     * @param amount the amount to add (must be positive)
     */
    void addWantedLevel(int amount);

    /**
     * Removes from the wanted level. Will not go below 0.
     *
     * @param amount the amount to remove (must be positive)
     */
    void removeWantedLevel(int amount);

    /**
     * Records a capture event. This saves the current wanted level to history
     * along with the capturing officer's UUID. The wanted level is NOT reset
     * by this method - use {@link #release()} to reset the wanted level.
     *
     * @param capturedByUniqueIdentifier the UUID of the officer who made the capture
     */
    void recordCapture(@NotNull UUID capturedByUniqueIdentifier);

    /**
     * Releases the criminal, resetting their wanted level to 0.
     * Should be called after the criminal has served their time or been processed.
     */
    void release();

    /**
     * Gets the history of all capture events for this criminal.
     *
     * @return collection of wanted level history entries, ordered by capture time
     */
    @NotNull Collection<WantedLevelHistoryEntryDto> getWantedLevelHistory();

    @Override
    @NotNull CriminalRecordDto toDto();
}

