package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PoliceRecord;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.SqlChunks;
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
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.VictimNoteConversion;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelManager;

/**
 * Implementation of PlayerRecordManager with caching and database persistence.
 */
public class PlayerRecordManagerImp implements PlayerRecordManager {

    private final @NotNull InvestigationManager investigationManager;
    /** Null when records live in memory only. */
    private final @Nullable HomelandDatabase database;

    // In-memory caches
    private final @NotNull Map<UUID, PoliceRecord> policeRecordCache = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, CriminalRecord> criminalRecordCache = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, List<WantedLevelHistoryEntryDto>> wantedLevelHistoryCache = new ConcurrentHashMap<>();
    /**
     * Whether every stored wanted record has been loaded into {@link #criminalRecordCache}. The cache
     * keeps what it loads and every change goes through it, so after that the table has nothing to add.
     */
    private volatile boolean wantedLoaded;
    /**
     * The jail, once its history has loaded. A record is built with its owner's jail history and kept for
     * the session, so a read asked for earlier in the boot waits for it.
     */
    private final @NotNull CompletableFuture<JailingManager> jailHistoryLoaded;

    /** A manager that keeps its records in memory only. */
    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @NotNull CompletableFuture<JailingManager> jailHistoryLoaded
    ) {
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
        this.database = null;
        this.jailHistoryLoaded = Objects.requireNonNull(jailHistoryLoaded, "jailHistoryLoaded");
    }

    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @NotNull HomelandDatabase database,
            @NotNull CompletableFuture<JailingManager> jailHistoryLoaded
    ) {
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
        this.database = database;
        this.jailHistoryLoaded = Objects.requireNonNull(jailHistoryLoaded, "jailHistoryLoaded");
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
                .thenApply(found -> found.map(row -> {
                    PoliceRecord record = new PoliceRecordImp(
                            row.playerUniqueIdentifier(),
                            row.createdAtEpochMs(),
                            investigationManager
                    );

                    policeRecordCache.put(playerUniqueIdentifier, record);
                    return record;
                }));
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
        return jailHistoryLoaded.thenCompose(jailing ->
                database.query(CriminalRecordMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                        .thenCompose(found -> found
                                // Load history
                                .map(row -> getWantedLevelHistory(playerUniqueIdentifier)
                                        .thenApply(history -> Optional.of(cached(
                                                getCriminalRecord(history, row, jailHistoryOf(jailing, playerUniqueIdentifier))))))
                                .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()))));
    }

    /**
     * Tells every record already in memory that the points carrying this note now name an account,
     * as the table was just told. A record read later comes from the table and needs no telling.
     * Main thread, where records change.
     */
    public void victimNamed(@NotNull VictimNoteConversion.Converted converted) {
        for (CriminalRecord cached : criminalRecordCache.values()) {
            if (cached instanceof CriminalRecordImp record) {
                record.victimNamed(converted);
            }
        }
        // The histories kept apart from the records, which a record is later built from. Copied
        // only where an entry changes: this runs once for each name, over every history held.
        wantedLevelHistoryCache.replaceAll((_, history) -> {
            if (history.stream().allMatch(entry -> WantedLevelManager.withVictim(entry, converted) == entry)) {
                return history;
            }
            List<WantedLevelHistoryEntryDto> told = new ArrayList<>(history);
            told.replaceAll(entry -> WantedLevelManager.withVictim(entry, converted));
            return told;
        });
    }

    @Override
    public @NotNull CompletableFuture<List<CriminalRecord>> findWantedCriminalRecords() {
        // Candidates from both sides: the table knows about players who have not been touched this
        // session, the cache knows about levels that changed since their row was written. Once the
        // table's wanted records are all in the cache, the cache alone answers.
        Set<UUID> candidates = new LinkedHashSet<>();
        for (CriminalRecord cached : criminalRecordCache.values()) {
            if (cached.wantedLevel() > 0) {
                candidates.add(cached.ownerUniqueIdentifier());
            }
        }

        CompletableFuture<Void> stored = database == null || wantedLoaded
                ? CompletableFuture.completedFuture(null)
                : jailHistoryLoaded.thenCompose(jailing -> loadWantedRecords(database, jailing)).thenAccept(wanted -> {
                    candidates.addAll(wanted);
                    wantedLoaded = true;
                });

        return stored.thenApply(_ -> candidates.stream()
                .map(criminalRecordCache::get)
                .filter(Objects::nonNull)
                // Final say to the loaded record: a stored row is only a candidate, the record is
                // what the rest of the plugin reads and mutates.
                .filter(record -> record.wantedLevel() > 0)
                .sorted(Comparator.comparingInt(CriminalRecord::wantedLevel).reversed())
                .toList());
    }

    /**
     * Loads into the cache every stored record whose wanted level is above zero, together with
     * their wanted history: one query for the records and one per {@link SqlChunks#SIZE} players
     * for the history, never one per player. A record already cached is kept as it is.
     *
     * @return the players whose stored record is wanted
     */
    private @NotNull CompletableFuture<List<UUID>> loadWantedRecords(
            @NotNull HomelandDatabase database, @NotNull JailingManager jailing) {
        return database.query(CriminalRecordMapper.class, CriminalRecordMapper::selectWanted).thenCompose(rows -> {
            List<UUID> wanted = rows.stream().map(CriminalRecordEntity::playerUniqueIdentifier).toList();
            List<CriminalRecordEntity> uncached = rows.stream()
                    .filter(row -> !criminalRecordCache.containsKey(row.playerUniqueIdentifier()))
                    .toList();
            List<UUID> historyToLoad = uncached.stream()
                    .map(CriminalRecordEntity::playerUniqueIdentifier)
                    .filter(player -> !wantedLevelHistoryCache.containsKey(player))
                    .toList();

            return database.query(WantedLevelHistoryMapper.class, mapper -> {
                List<WantedLevelHistoryEntity> history = new ArrayList<>();
                for (List<UUID> chunk : SqlChunks.of(historyToLoad)) {
                    history.addAll(mapper.selectByCriminals(chunk));
                }
                return history;
            }).thenApply(historyRows -> {
                Map<UUID, List<WantedLevelHistoryEntryDto>> loaded = new HashMap<>();
                historyToLoad.forEach(player -> loaded.put(player, new ArrayList<>()));
                for (WantedLevelHistoryEntity row : historyRows) {
                    Objects.requireNonNull(loaded.get(row.criminalUniqueIdentifier()), "Every row is of a player asked for.").add(toEntry(row));
                }
                loaded.forEach(wantedLevelHistoryCache::putIfAbsent);

                // Grouped once: read per player, the whole jail history was walked once each.
                Map<UUID, List<JailHistoryDto>> jailHistoryByPlayer = jailing
                        .jailHistoryDtos()
                        .stream()
                        .collect(Collectors.groupingBy(JailHistoryDto::criminalUniqueIdentifier,
                                Collectors.toUnmodifiableList()));
                for (CriminalRecordEntity row : uncached) {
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
        CriminalRecord earlier = criminalRecordCache.putIfAbsent(loaded.ownerUniqueIdentifier(), loaded);
        return earlier != null ? earlier : loaded;
    }

    private @NotNull List<JailHistoryDto> jailHistoryOf(@NotNull JailingManager jailing, @NotNull UUID player) {
        return jailing
                .jailHistoryDtos()
                .stream()
                .filter(jailHistoryDto -> jailHistoryDto.criminalUniqueIdentifier().equals(player))
                .toList();
    }

    private @NotNull CriminalRecordImp getCriminalRecord(
            @NotNull Collection<WantedLevelHistoryEntryDto> history,
            @NotNull CriminalRecordEntity row,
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
        policeRecordCache.put(record.ownerUniqueIdentifier(), record);

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        PoliceRecordEntity row = new PoliceRecordEntity(record.ownerUniqueIdentifier(), record.createdAtEpochMs());
        return database.update(PoliceRecordMapper.class, mapper -> mapper.upsert(row));
    }

    @Override
    public @NotNull CompletableFuture<Void> saveCriminalRecord(@NotNull CriminalRecord record) {
        Objects.requireNonNull(record, "record");

        // Update cache
        criminalRecordCache.put(record.ownerUniqueIdentifier(), record);

        // Set the player record manager on the implementation for history persistence
        if (record instanceof CriminalRecordImp impl) {
            impl.setPlayerRecordManager(this);
        }

        // No database repository available
        if (database == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        CriminalRecordEntity row = new CriminalRecordEntity(
                record.ownerUniqueIdentifier(), record.wantedLevel(), record.createdAtEpochMs());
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
        Optional<ChargeJudgement> judged = entry.judgedBy();
        WantedLevelHistoryEntity row = new WantedLevelHistoryEntity(
                entry.changeUuid(),
                entry.criminalUniqueIdentifier(),
                entry.changedAtEpochMs(),
                entry.previousWantedLevel(),
                entry.newWantedLevel(),
                entry.actorIdentifier().orElse(null),
                entry.reason().orElse(null),
                entry.investigationUniqueIdentifier().orElse(null),
                entry.metadata().orElse(null),
                entry.sentenceMinutes().isPresent() ? entry.sentenceMinutes().getAsInt() : null,
                entry.removesChangeUuid().orElse(null),
                entry.fineCents().isPresent() ? entry.fineCents().getAsLong() : null,
                judged.map(ChargeJudgement::windowMs).orElse(null),
                judged.map(ChargeJudgement::fairShareFraction).orElse(null),
                judged.map(ChargeJudgement::defendOthers).orElse(null),
                judged.map(ChargeJudgement::stepInGraceMs).filter(OptionalLong::isPresent).map(OptionalLong::getAsLong)
                        .orElse(null),
                entry.victimUniqueIdentifier().orElse(null));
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

    private static @NotNull WantedLevelHistoryEntryDto toEntry(@NotNull WantedLevelHistoryEntity row) {
        return new WantedLevelHistoryEntryDto(
                row.changeUuid(),
                row.criminalUniqueIdentifier(),
                row.changedAtEpochMs(),
                row.previousWantedLevel(),
                row.newWantedLevel(),
                Optional.ofNullable(row.actorIdentifier()),
                Optional.ofNullable(row.reason()),
                Optional.ofNullable(row.investigationUniqueIdentifier()),
                Optional.ofNullable(row.metadata()),
                row.sentenceMinutes() == null ? OptionalInt.empty() : OptionalInt.of(row.sentenceMinutes()),
                Optional.ofNullable(row.removesChangeUuid()),
                row.fineCents() == null ? OptionalLong.empty() : OptionalLong.of(row.fineCents()),
                Optional.ofNullable(row.victimUniqueIdentifier()),
                row.judgement());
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
                        .map(WantedLevelHistoryEntity::criminalUniqueIdentifier)
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
    }
}
