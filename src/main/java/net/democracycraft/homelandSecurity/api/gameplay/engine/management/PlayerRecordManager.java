package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manages player records (police and criminal).
 */
public interface PlayerRecordManager {

    /**
     * Gets or creates a police record for the player.
     * If no record exists, a new one will be created.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return a future that completes with the police record
     */
    @NotNull CompletableFuture<PoliceRecord> getOrCreatePoliceRecord(@NotNull UUID playerUniqueIdentifier);

    /**
     * Gets or creates a criminal record for the player.
     * If no record exists, a new one will be created.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return a future that completes with the criminal record
     */
    @NotNull CompletableFuture<CriminalRecord> getOrCreateCriminalRecord(@NotNull UUID playerUniqueIdentifier);

    /**
     * Finds an existing police record for the player.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return a future that completes with an Optional containing the record if found
     */
    @NotNull CompletableFuture<Optional<PoliceRecord>> findPoliceRecord(@NotNull UUID playerUniqueIdentifier);

    /**
     * Finds an existing criminal record for the player.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return a future that completes with an Optional containing the record if found
     */
    @NotNull CompletableFuture<Optional<CriminalRecord>> findCriminalRecord(@NotNull UUID playerUniqueIdentifier);

    /**
     * The criminal record already in memory, without going to the database.
     * <p>
     * For the callers that have to answer now and cannot wait on a future - cancelling a teleport
     * is decided within the event, and a record that arrives a tick later arrives after the player
     * has already gone. Empty means "not loaded", never "no record": a caller that treats it as an
     * answer about the player rather than about the cache will be wrong for anyone whose record
     * has not been touched this session.
     *
     * @param playerUniqueIdentifier the player
     * @return their cached record, or empty when none is loaded
     */
    @NotNull Optional<CriminalRecord> getCachedCriminalRecord(@NotNull UUID playerUniqueIdentifier);

    /**
     * Finds every player who currently has a wanted level above zero.
     * <p>
     * Reads the stored records and then re-checks each one against the live in-memory record, so a
     * level that changed since the row was written decides the result: a player pardoned a second
     * ago is not listed, and one who just became wanted is.
     *
     * @return a future completing with the wanted players' criminal records, highest level first
     */
    @NotNull CompletableFuture<List<CriminalRecord>> findWantedCriminalRecords();

    /**
     * Saves a police record to the database.
     *
     * @param record the record to save
     * @return a future that completes when the save is done
     */
    @NotNull CompletableFuture<Void> savePoliceRecord(@NotNull PoliceRecord record);

    /**
     * Saves a criminal record to the database.
     *
     * @param record the record to save
     * @return a future that completes when the save is done
     */
    @NotNull CompletableFuture<Void> saveCriminalRecord(@NotNull CriminalRecord record);

    /**
     * Saves a wanted level history entry to the database.
     *
     * @param entry the history entry to save
     * @return a future that completes when the save is done
     */
    @NotNull CompletableFuture<Void> saveWantedLevelHistoryEntry(@NotNull WantedLevelHistoryEntryDto entry);

    /**
     * Gets the wanted level history for a criminal.
     *
     * @param criminalUniqueIdentifier the criminal's UUID
     * @return a future that completes with the collection of history entries
     */
    @NotNull CompletableFuture<Collection<WantedLevelHistoryEntryDto>> getWantedLevelHistory(@NotNull UUID criminalUniqueIdentifier);
}

