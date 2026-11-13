package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CriminalRecordImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.PoliceRecordImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.SqlChunks;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CriminalRecordRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PoliceRecordRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.WantedLevelHistoryRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CriminalRecordMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PoliceRecordMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.WantedLevelHistoryMapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Implementation of PlayerRecordManager with caching and database persistence.
 */
public class PlayerRecordManagerImp implements PlayerRecordManager {

    private final InvestigationManager investigationManager;
    /** Null when records live in memory only. */
    private final @Nullable HomelandDatabase database;

    // In-memory caches
    private final Map<UUID, PoliceRecord> policeRecordCache = new ConcurrentHashMap<>();
    private final Map<UUID, CriminalRecord> criminalRecordCache = new ConcurrentHashMap<>();
    private final Map<UUID, List<WantedLevelHistoryEntryDto>> wantedLevelHistoryCache = new ConcurrentHashMap<>();
    /**
     * Whether every stored wanted record has been loaded into {@link #criminalRecordCache}. The cache
     * keeps what it loads and every change goes through it, so after that the table has nothing to add.
     */
    private volatile boolean wantedLoaded;
    private final HomelandSecurity plugin;

    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @Nullable HomelandDatabase database,
            @NotNull HomelandSecurity plugin
    ) {
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
        this.database = database;
        this.plugin = plugin;
    }


    @Override
    public @NotNull CompletableFuture<PoliceRecord> getOrCreatePoliceRecord(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");

        // Check cache first
        PoliceRecord cached = policeRecordCache.get(playerUniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        // Try to load from database
        return findPoliceRecord(playerUniqueIdentifier)
                .thenCompose(optionalRecord -> {
                    if (optionalRecord.isPresent()) {
                        return CompletableFuture.completedFuture(optionalRecord.get());
                    }

                    // Create new record
                    PoliceRecord newRecord = new PoliceRecordImp(
                            playerUniqueIdentifier,
                            System.currentTimeMillis(),
                            investigationManager
                    );

                    // Save and cache
                    return savePoliceRecord(newRecord)
                            .thenApply(_ -> {
                                policeRecordCache.put(playerUniqueIdentifier, newRecord);
                                return newRecord;
                            });
                });
    }

    @Override
    public @NotNull CompletableFuture<CriminalRecord> getOrCreateCriminalRecord(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");

        // Check cache first
        CriminalRecord cached = criminalRecordCache.get(playerUniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        // Try to load from database
        return findCriminalRecord(playerUniqueIdentifier)
                .thenCompose(optionalRecord -> {
                    if (optionalRecord.isPresent()) {
                        return CompletableFuture.completedFuture(optionalRecord.get());
                    }

                    // Create new record
                    CriminalRecordImp newRecord = new CriminalRecordImp(
                            playerUniqueIdentifier,
                            System.currentTimeMillis(),
                            0,
                            investigationManager
                    );
                    newRecord.setPlayerRecordManager(this);

                    // Cached before it is saved, and only if nobody cached one meanwhile, so one player
                    // never has two record objects.
                    CriminalRecord kept = cached(newRecord);
                    if (kept != newRecord) {
                        return CompletableFuture.completedFuture(kept);
                    }
                    return saveCriminalRecord(newRecord).thenApply(_ -> newRecord);
                });
    }

    @Override
    public @NotNull CompletableFuture<Optional<PoliceRecord>> findPoliceRecord(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");

        // Check cache first
        PoliceRecord cached = policeRecordCache.get(playerUniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(cached));
        }

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        // Load from database
        return database.query(PoliceRecordMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenApply(row -> {
                    if (row == null) {
                        return Optional.empty();
                    }

                    PoliceRecord record = new PoliceRecordImp(
                            row.playerUniqueIdentifier(),
                            row.createdAtEpochMs(),
                            investigationManager
                    );

                    policeRecordCache.put(playerUniqueIdentifier, record);
                    return Optional.of(record);
                });
    }

    @Override
    public @NotNull Optional<CriminalRecord> getCachedCriminalRecord(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(criminalRecordCache.get(playerUniqueIdentifier));
    }

    @Override
    public @NotNull CompletableFuture<Optional<CriminalRecord>> findCriminalRecord(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");

        // Check cache first
        CriminalRecord cached = criminalRecordCache.get(playerUniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(cached));
        }

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        // Load from database
        return database.query(CriminalRecordMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenCompose(row -> {
                    if (row == null) {
                        return CompletableFuture.completedFuture(Optional.empty());
                    }

                    // Load history
                    return getWantedLevelHistory(playerUniqueIdentifier)
                            .thenApply(history -> {
                                return Optional.of(cached(
                                        getCriminalRecord(history, row, jailHistoryOf(playerUniqueIdentifier))));
                            });
                });
    }

    @Override
    public @NotNull CompletableFuture<List<CriminalRecord>> findWantedCriminalRecords() {
        // Candidates from both sides: the table knows about players who have not been touched this
        // session, the cache knows about levels that changed since their row was written. Once the
        // table's wanted records are all in the cache, the cache alone answers.
        Set<UUID> candidates = new LinkedHashSet<>();
        for (CriminalRecord cached : criminalRecordCache.values()) {
            if (cached.getWantedLevel() > 0) {
                candidates.add(cached.getOwnerUniqueIdentifier());
            }
        }

        CompletableFuture<Void> stored = database == null || wantedLoaded
                ? CompletableFuture.completedFuture(null)
                : loadWantedRecords(database).thenAccept(wanted -> {
                    candidates.addAll(wanted);
                    wantedLoaded = true;
                });

        return stored.thenApply(_ -> candidates.stream()
                .map(criminalRecordCache::get)
                .filter(Objects::nonNull)
                // Final say to the loaded record: a stored row is only a candidate, the record is
                // what the rest of the plugin reads and mutates.
                .filter(record -> record.getWantedLevel() > 0)
                .sorted(Comparator.comparingInt(CriminalRecord::getWantedLevel).reversed())
                .toList());
    }

    /**
     * Loads into the cache every stored record whose wanted level is above zero, together with
     * their wanted history: one query for the records and one per {@link SqlChunks#SIZE} players
     * for the history, never one per player. A record already cached is kept as it is.
     *
     * @return the players whose stored record is wanted
     */
    private @NotNull CompletableFuture<List<UUID>> loadWantedRecords(@NotNull HomelandDatabase database) {
        return database.query(CriminalRecordMapper.class, CriminalRecordMapper::selectWanted).thenCompose(rows -> {
            List<UUID> wanted = rows.stream().map(CriminalRecordRow::playerUniqueIdentifier).toList();
            List<CriminalRecordRow> uncached = rows.stream()
                    .filter(row -> !criminalRecordCache.containsKey(row.playerUniqueIdentifier()))
                    .toList();
            List<UUID> historyToLoad = uncached.stream()
                    .map(CriminalRecordRow::playerUniqueIdentifier)
                    .filter(player -> !wantedLevelHistoryCache.containsKey(player))
                    .toList();

            return database.query(WantedLevelHistoryMapper.class, mapper -> {
                List<WantedLevelHistoryRow> history = new ArrayList<>();
                for (List<UUID> chunk : SqlChunks.of(historyToLoad)) {
                    history.addAll(mapper.selectByCriminals(chunk));
                }
                return history;
            }).thenApply(historyRows -> {
                Map<UUID, List<WantedLevelHistoryEntryDto>> loaded = new HashMap<>();
                historyToLoad.forEach(player -> loaded.put(player, new ArrayList<>()));
                for (WantedLevelHistoryRow row : historyRows) {
                    loaded.get(row.criminalUniqueIdentifier()).add(toEntry(row));
                }
                loaded.forEach(wantedLevelHistoryCache::putIfAbsent);

                // Grouped once: read per player, the whole jail history was walked once each.
                Map<UUID, List<JailHistoryDto>> jailHistoryByPlayer = plugin.getJailingManager()
                        .getJailHistoryDtos()
                        .stream()
                        .collect(Collectors.groupingBy(JailHistoryDto::criminalUniqueIdentifier,
                                Collectors.toUnmodifiableList()));
                for (CriminalRecordRow row : uncached) {
                    UUID player = row.playerUniqueIdentifier();
                    List<WantedLevelHistoryEntryDto> history = wantedLevelHistoryCache.getOrDefault(player, List.of());
                    cached(getCriminalRecord(new ArrayList<>(history), row,
                            jailHistoryByPlayer.getOrDefault(player, List.of())));
                }
                return wanted;
            });
        });
    }

    /**
     * The record the cache holds for {@code loaded}'s player: {@code loaded}, unless another load put
     * one there first, which is then kept. Every record a read builds goes in through here, so two
     * loads of one player that overlap, such as the wanted board's and a file's, leave one object that
     * every caller then reads and changes.
     */
    private @NotNull CriminalRecord cached(@NotNull CriminalRecord loaded) {
        CriminalRecord earlier = criminalRecordCache.putIfAbsent(loaded.getOwnerUniqueIdentifier(), loaded);
        return earlier != null ? earlier : loaded;
    }

    private @NotNull List<JailHistoryDto> jailHistoryOf(@NotNull UUID player) {
        return plugin.getJailingManager()
                .getJailHistoryDtos()
                .stream()
                .filter(jailHistoryDto -> jailHistoryDto.criminalUniqueIdentifier().equals(player))
                .toList();
    }

    private @NotNull CriminalRecordImp getCriminalRecord(
            @NotNull Collection<WantedLevelHistoryEntryDto> history,
            @NotNull CriminalRecordRow row,
            @NotNull List<JailHistoryDto> jailHistory
    ) {
        CriminalRecordImp record = new CriminalRecordImp(
                row.playerUniqueIdentifier(),
                row.createdAtEpochMs(),
                row.wantedLevel(),
                investigationManager,
                history,
                jailHistory
        );

        record.setPlayerRecordManager(this);
        return record;
    }

    @Override
    public @NotNull CompletableFuture<Void> savePoliceRecord(@NotNull PoliceRecord record) {
        Objects.requireNonNull(record, "record");

        // Update cache
        policeRecordCache.put(record.getOwnerUniqueIdentifier(), record);

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        PoliceRecordRow row = new PoliceRecordRow(record.getOwnerUniqueIdentifier(), record.getCreatedAtEpochMs());
        return database.update(PoliceRecordMapper.class, mapper -> mapper.upsert(row));
    }

    @Override
    public @NotNull CompletableFuture<Void> saveCriminalRecord(@NotNull CriminalRecord record) {
        Objects.requireNonNull(record, "record");

        // Update cache
        criminalRecordCache.put(record.getOwnerUniqueIdentifier(), record);

        // Set the player record manager on the implementation for history persistence
        if (record instanceof CriminalRecordImp impl) {
            impl.setPlayerRecordManager(this);
        }

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        CriminalRecordRow row = new CriminalRecordRow(
                record.getOwnerUniqueIdentifier(), record.getWantedLevel(), record.getCreatedAtEpochMs());
        return database.update(CriminalRecordMapper.class, mapper -> mapper.upsert(row));
    }

    @Override
    public @NotNull CompletableFuture<Void> saveWantedLevelHistoryEntry(@NotNull WantedLevelHistoryEntryDto entry) {
        Objects.requireNonNull(entry, "entry");

        // Update cache
        wantedLevelHistoryCache
                .computeIfAbsent(entry.criminalUniqueIdentifier(), _ -> new ArrayList<>())
                .add(entry);

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        WantedLevelHistoryRow row = new WantedLevelHistoryRow(
                entry.changeUuid(),
                entry.criminalUniqueIdentifier(),
                entry.changedAtEpochMs(),
                entry.previousWantedLevel(),
                entry.newWantedLevel(),
                entry.actorIdentifier(),
                entry.reason(),
                entry.investigationUniqueIdentifier(),
                entry.metadata(),
                entry.sentenceMinutes(),
                entry.removesChangeUuid(),
                entry.fineCents().isPresent() ? entry.fineCents().getAsLong() : null);
        return database.update(WantedLevelHistoryMapper.class, mapper -> mapper.upsert(row));
    }

    /**
     * Deletes wanted entries of a deleted case, from the history cache and from the database.
     * <p>
     * The record's own copy is the caller's to erase, through
     * {@link CriminalRecordImp#eraseWantedEntries}, together with the level those entries made up.
     *
     * @param criminalUniqueIdentifier whose entries these are
     * @param changeUuids              the entries to delete
     * @return a future completing once every row has been deleted
     */
    public @NotNull CompletableFuture<Void> eraseWantedHistoryEntries(
            @NotNull UUID criminalUniqueIdentifier,
            @NotNull Set<UUID> changeUuids
    ) {
        List<WantedLevelHistoryEntryDto> cached = wantedLevelHistoryCache.get(criminalUniqueIdentifier);
        if (cached != null) {
            cached.removeIf(entry -> changeUuids.contains(entry.changeUuid()));
        }

        if (database == null || changeUuids.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        return database.update(WantedLevelHistoryMapper.class, mapper -> {
            for (List<UUID> chunk : SqlChunks.of(changeUuids)) {
                mapper.deleteByChanges(chunk);
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Collection<WantedLevelHistoryEntryDto>> getWantedLevelHistory(@NotNull UUID criminalUniqueIdentifier) {
        Objects.requireNonNull(criminalUniqueIdentifier, "criminalUniqueIdentifier");

        // Check cache first
        List<WantedLevelHistoryEntryDto> cached = wantedLevelHistoryCache.get(criminalUniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(new ArrayList<>(cached));
        }

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(List.of());
        }

        // Load from database
        return database.query(WantedLevelHistoryMapper.class, mapper -> mapper.selectByCriminal(criminalUniqueIdentifier))
                .thenApply(rows -> {
                    List<WantedLevelHistoryEntryDto> history = rows.stream()
                            .map(PlayerRecordManagerImp::toEntry)
                            .toList();

                    wantedLevelHistoryCache.put(criminalUniqueIdentifier, new ArrayList<>(history));
                    return history;
                });
    }

    private static @NotNull WantedLevelHistoryEntryDto toEntry(@NotNull WantedLevelHistoryRow row) {
        return new WantedLevelHistoryEntryDtoImp(
                row.changeUuid(),
                row.criminalUniqueIdentifier(),
                row.changedAtEpochMs(),
                row.previousWantedLevel(),
                row.newWantedLevel(),
                row.actorIdentifier(),
                row.reason(),
                row.investigationUniqueIdentifier(),
                row.metadata(),
                row.sentenceMinutes(),
                row.removesChangeUuid(),
                row.fineCents() == null ? OptionalLong.empty() : OptionalLong.of(row.fineCents()));
    }

    /**
     * The players any wanted entry filed under this case belongs to, read from the table so that a
     * player whose history is not cached is found too.
     */
    public @NotNull CompletableFuture<Set<UUID>> findPlayersWithEntriesFor(@NotNull UUID investigationUniqueIdentifier) {
        if (database == null) {
            return CompletableFuture.completedFuture(Set.of());
        }
        return database.query(WantedLevelHistoryMapper.class, mapper -> mapper.selectByInvestigation(investigationUniqueIdentifier))
                .thenApply(rows -> rows.stream()
                        .map(WantedLevelHistoryRow::criminalUniqueIdentifier)
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
    }
}
