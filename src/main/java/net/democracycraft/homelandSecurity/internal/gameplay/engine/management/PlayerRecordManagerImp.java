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
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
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

/**
 * Implementation of PlayerRecordManager with caching and database persistence.
 */
public class PlayerRecordManagerImp implements PlayerRecordManager {

    private final InvestigationManager investigationManager;
    private final PoliceRecordDaoRepository policeRecordDaoRepository;
    private final CriminalRecordDaoRepository criminalRecordDaoRepository;
    private final WantedLevelHistoryDaoRepository wantedLevelHistoryDaoRepository;

    // In-memory caches
    private final Map<UUID, PoliceRecord> policeRecordCache = new ConcurrentHashMap<>();
    private final Map<UUID, CriminalRecord> criminalRecordCache = new ConcurrentHashMap<>();
    private final Map<UUID, List<WantedLevelHistoryEntryDto>> wantedLevelHistoryCache = new ConcurrentHashMap<>();
    private final HomelandSecurity plugin;

    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @Nullable PoliceRecordDaoRepository policeRecordDaoRepository,
            @Nullable CriminalRecordDaoRepository criminalRecordDaoRepository,
            @Nullable WantedLevelHistoryDaoRepository wantedLevelHistoryDaoRepository,
            @NotNull HomelandSecurity plugin
    ) {
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
        this.policeRecordDaoRepository = policeRecordDaoRepository;
        this.criminalRecordDaoRepository = criminalRecordDaoRepository;
        this.wantedLevelHistoryDaoRepository = wantedLevelHistoryDaoRepository;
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

                    // Save and cache
                    return saveCriminalRecord(newRecord)
                            .thenApply(_ -> {
                                criminalRecordCache.put(playerUniqueIdentifier, newRecord);
                                return newRecord;
                            });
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
        if (policeRecordDaoRepository == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        // Load from database
        return policeRecordDaoRepository.findOneByColumnAsync("player_unique_identifier",playerUniqueIdentifier)
                .thenApply(optionalDao -> {
                    if (optionalDao.isEmpty()) {
                        return Optional.empty();
                    }

                    var dao = optionalDao.get();
                    PoliceRecord record = new PoliceRecordImp(
                            dao.getPlayerUniqueIdentifier(),
                            dao.getCreatedAtEpochMs(),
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
        if (criminalRecordDaoRepository == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        // Load from database
        return criminalRecordDaoRepository.findOneByColumnAsync("player_unique_identifier", playerUniqueIdentifier)
                .thenCompose(optionalDao -> {
                    if (optionalDao.isEmpty()) {
                        return CompletableFuture.completedFuture(Optional.empty());
                    }

                    var dao = optionalDao.get();

                    // Load history
                    return getWantedLevelHistory(playerUniqueIdentifier)
                            .thenApply(history -> {

                                var jailHistory =  plugin.getJailingManager()
                                        .getJailHistoryDtos()
                                        .stream()
                                        .filter(jailHistoryDto ->
                                                jailHistoryDto
                                                        .criminalUniqueIdentifier()
                                                        .equals(playerUniqueIdentifier)
                                        ).toList();

                                CriminalRecordImp record = getCriminalRecord(history, dao, jailHistory);
                                criminalRecordCache.put(playerUniqueIdentifier, record);
                                return Optional.of(record);
                            });
                });
    }

    @Override
    public @NotNull CompletableFuture<List<CriminalRecord>> findWantedCriminalRecords() {
        // Candidates from both sides: the table knows about players who have not been touched this
        // session, the cache knows about levels that changed since their row was written.
        Set<UUID> candidates = new LinkedHashSet<>();
        for (CriminalRecord cached : criminalRecordCache.values()) {
            if (cached.getWantedLevel() > 0) {
                candidates.add(cached.getOwnerUniqueIdentifier());
            }
        }

        CompletableFuture<Void> stored = criminalRecordDaoRepository == null
                ? CompletableFuture.completedFuture(null)
                : criminalRecordDaoRepository.loadAllAsync().thenAccept(daos -> {
                    for (CriminalRecordDao dao : daos) {
                        if (dao.getWantedLevel() > 0) {
                            candidates.add(dao.getPlayerUniqueIdentifier());
                        }
                    }
                });

        return stored.thenCompose(_ -> {
            List<CompletableFuture<Optional<CriminalRecord>>> lookups = candidates.stream()
                    .map(this::findCriminalRecord)
                    .toList();

            return CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))
                    .thenApply(_ -> lookups.stream()
                            .map(lookup -> lookup.getNow(Optional.empty()))
                            .flatMap(Optional::stream)
                            // Final say to the loaded record: a stored row is only a candidate, the
                            // record is what the rest of the plugin reads and mutates.
                            .filter(record -> record.getWantedLevel() > 0)
                            .sorted(Comparator.comparingInt(CriminalRecord::getWantedLevel).reversed())
                            .toList());
        });
    }

    private @NotNull CriminalRecordImp getCriminalRecord(
            @NotNull Collection<WantedLevelHistoryEntryDto> history,
            @NotNull CriminalRecordDao dao,
            @NotNull List<JailHistoryDto> jailHistory
    ) {
        CriminalRecordImp record = new CriminalRecordImp(
                dao.getPlayerUniqueIdentifier(),
                dao.getCreatedAtEpochMs(),
                dao.getWantedLevel(),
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
        if (policeRecordDaoRepository == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        PoliceRecordDaoImpl entity = PoliceRecordDaoImpl.builder()
                .playerUniqueIdentifier(record.getOwnerUniqueIdentifier())
                .createdAtEpochMs(record.getCreatedAtEpochMs())
                .build();

        return policeRecordDaoRepository.saveAsync(entity)
                .thenApply(_ -> null);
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
        if (criminalRecordDaoRepository == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        CriminalRecordDaoImpl entity = CriminalRecordDaoImpl.builder()
                .playerUniqueIdentifier(record.getOwnerUniqueIdentifier())
                .createdAtEpochMs(record.getCreatedAtEpochMs())
                .wantedLevel(record.getWantedLevel())
                .build();

        return criminalRecordDaoRepository.saveAsync(entity)
                .thenApply(_ -> null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveWantedLevelHistoryEntry(@NotNull WantedLevelHistoryEntryDto entry) {
        Objects.requireNonNull(entry, "entry");

        // Update cache
        wantedLevelHistoryCache
                .computeIfAbsent(entry.criminalUniqueIdentifier(), _ -> new ArrayList<>())
                .add(entry);

        // No database repository available
        if (wantedLevelHistoryDaoRepository == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        WantedLevelHistoryDaoImpl entity = WantedLevelHistoryDaoImpl.builder()
                .criminalUniqueIdentifier(entry.criminalUniqueIdentifier())
                .changedAtEpochMs(entry.changedAtEpochMs())
                .newWantedLevel(entry.newWantedLevel())
                .actorIdentifier(entry.actorIdentifier())
                .changeUuid(entry.changeUuid())
                .previousWantedLevel(entry.previousWantedLevel())
                .investigationUniqueIdentifier(entry.investigationUniqueIdentifier())
                .reason(entry.reason())
                .metadata(entry.metadata())
                .sentenceMinutes(entry.sentenceMinutes())
                .removesChangeUuid(entry.removesChangeUuid())
                .fineCents(entry.fineCents().isPresent() ? entry.fineCents().getAsLong() : null)
                .build();

        return wantedLevelHistoryDaoRepository.saveAsync(entity)
                .thenApply(_ -> null);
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

        if (wantedLevelHistoryDaoRepository == null || changeUuids.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<CompletableFuture<Boolean>> deletes = changeUuids.stream()
                .map(wantedLevelHistoryDaoRepository::deleteByKeyAsync)
                .toList();
        return CompletableFuture.allOf(deletes.toArray(new CompletableFuture<?>[0]));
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
        if (wantedLevelHistoryDaoRepository == null) {
            return CompletableFuture.completedFuture(List.of());
        }

        // Load from database
        return wantedLevelHistoryDaoRepository.findByColumnAsync("criminal_unique_identifier", criminalUniqueIdentifier)
                .thenApply(daoList -> {
                    List<WantedLevelHistoryEntryDto> history = daoList.stream()
                            .map(dao -> (WantedLevelHistoryEntryDto) new WantedLevelHistoryEntryDtoImp(
                                    dao.getChangeUuid(),
                                    dao.getCriminalUniqueIdentifier(),
                                    dao.getChangedAtEpochMs(),
                                    dao.getPreviousWantedLevel(),
                                    dao.getNewWantedLevel(),
                                    dao.getActorIdentifier(),
                                    dao.getReason(),
                                    dao.getInvestigationUniqueIdentifier(),
                                    dao.getMetadata(),
                                    dao.getSentenceMinutes(),
                                    dao.getRemovesChangeUuid(),
                                    dao.getFineCents() == null
                                            ? OptionalLong.empty() : OptionalLong.of(dao.getFineCents())
                            ))
                            .toList();

                    wantedLevelHistoryCache.put(criminalUniqueIdentifier, new ArrayList<>(history));
                    return history;
                });
    }
}
