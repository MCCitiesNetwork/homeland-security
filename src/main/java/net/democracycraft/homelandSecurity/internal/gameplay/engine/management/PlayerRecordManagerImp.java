package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CriminalRecordImp;
import net.democracycraft.homelandSecurity.internal.gameplay.record.PoliceRecordImp;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.CriminalRecordDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.CriminalRecordDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PoliceRecordDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PoliceRecordDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.WantedLevelHistoryDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.WantedLevelHistoryDaoRepository;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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

    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @Nullable PoliceRecordDaoRepository policeRecordDaoRepository,
            @Nullable CriminalRecordDaoRepository criminalRecordDaoRepository,
            @Nullable WantedLevelHistoryDaoRepository wantedLevelHistoryDaoRepository
    ) {
        this.investigationManager = Objects.requireNonNull(investigationManager, "investigationManager");
        this.policeRecordDaoRepository = policeRecordDaoRepository;
        this.criminalRecordDaoRepository = criminalRecordDaoRepository;
        this.wantedLevelHistoryDaoRepository = wantedLevelHistoryDaoRepository;
    }

    /**
     * @deprecated Use the constructor with WantedLevelHistoryDaoRepository instead.
     */
    @Deprecated
    public PlayerRecordManagerImp(
            @NotNull InvestigationManager investigationManager,
            @Nullable PoliceRecordDaoRepository policeRecordDaoRepository,
            @Nullable CriminalRecordDaoRepository criminalRecordDaoRepository
    ) {
        this(investigationManager, policeRecordDaoRepository, criminalRecordDaoRepository, null);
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
                            .thenApply(ignored -> {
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
                            .thenApply(ignored -> {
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
                        return CompletableFuture.completedFuture(Optional.<CriminalRecord>empty());
                    }

                    var dao = optionalDao.get();

                    // Load history
                    return getWantedLevelHistory(playerUniqueIdentifier)
                            .thenApply(history -> {
                                CriminalRecordImp record = new CriminalRecordImp(
                                        dao.getPlayerUniqueIdentifier(),
                                        dao.getCreatedAtEpochMs(),
                                        dao.getWantedLevel(),
                                        investigationManager,
                                        history
                                );

                                record.setPlayerRecordManager(this);
                                criminalRecordCache.put(playerUniqueIdentifier, record);
                                return Optional.<CriminalRecord>of(record);
                            });
                });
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
                .thenApply(ignored -> null);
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
                .thenApply(ignored -> null);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveWantedLevelHistoryEntry(@NotNull WantedLevelHistoryEntryDto entry) {
        Objects.requireNonNull(entry, "entry");

        // Update cache
        wantedLevelHistoryCache
                .computeIfAbsent(entry.criminalUniqueIdentifier(), k -> new ArrayList<>())
                .add(entry);

        // No database repository available
        if (wantedLevelHistoryDaoRepository == null) {
            return CompletableFuture.completedFuture(null);
        }

        // Save to database
        WantedLevelHistoryDaoImpl entity = WantedLevelHistoryDaoImpl.builder()
                .criminalUniqueIdentifier(entry.criminalUniqueIdentifier())
                .capturedAtEpochMs(entry.capturedAtEpochMs())
                .wantedLevelAtCapture(entry.wantedLevelAtCapture())
                .capturedByUniqueIdentifier(entry.capturedByUniqueIdentifier())
                .build();

        return wantedLevelHistoryDaoRepository.saveAsync(entity)
                .thenApply(ignored -> null);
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
                                    dao.getCriminalUniqueIdentifier(),
                                    dao.getCapturedAtEpochMs(),
                                    dao.getWantedLevelAtCapture(),
                                    dao.getCapturedByUniqueIdentifier()
                            ))
                            .toList();

                    wantedLevelHistoryCache.put(criminalUniqueIdentifier, new ArrayList<>(history));
                    return history;
                });
    }
}

