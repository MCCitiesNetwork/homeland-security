package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

public class InvestigationScannerLocations {

    /**
     * Looked up on each use, not resolved once.
     * <p>
     * This is built during {@code onEnable} and the database is not started until {@code lateInit},
     * so there is no database to hold at construction time. Taking one by value here would throw on
     * startup; taking the whole plugin was how that was avoided before.
     */
    private final @NotNull Supplier<HomelandDatabase> database;

    private final @NotNull Logger logger;

    private final @NotNull CopyOnWriteArrayList<LocationDto> cachedLocations = new CopyOnWriteArrayList<>();

    /** The worlds a skip has been logged for already, so a scanner in a missing world is warned of once. */
    private final @NotNull Set<UUID> warnedWorlds = ConcurrentHashMap.newKeySet();

    private volatile boolean loaded = false;

    public InvestigationScannerLocations(
            @NotNull Supplier<HomelandDatabase> database,
            @NotNull Logger logger
    ) {
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Returns an unmodifiable list of the scanners the cache holds that stand in a loaded world, worked out
     * afresh on each call, so keep the list only for as long as one decision needs it.
     * Empty if not yet loaded. A scanner in a world that is not loaded is left out (so a screen built from
     * this cannot offer to remove it), and logged the first time its world is found missing.
     * <p>
     * The cache holds positions, not {@code Location}s: the world is looked up here, so call this on the
     * main thread.
     */
    public @NotNull @Unmodifiable List<Location> locations() {
        return List.copyOf(located(List.copyOf(cachedLocations), LocationDto::asBukkitLocation, warnedWorlds, logger));
    }

    /**
     * How many scanners {@link #locations()} holds, which is what a player is shown. Call it on the main
     * thread, as it asks the server for each world.
     */
    public int loadedCount() {
        return (int) cachedLocations.stream()
                .filter(position -> position.asBukkitLocation().isPresent())
                .count();
    }

    /**
     * How many scanner positions are stored, for the boot log. One whose world is not loaded is counted
     * though {@link #locations()} leaves it out, so show a player {@link #loadedCount()} and not
     * this. Reads no world, so any thread may call it.
     */
    public int storedCount() {
        return cachedLocations.size();
    }

    public boolean isLoaded() {
        return loaded;
    }

    public boolean contains(@NotNull Location location) {
        return cachedLocations.stream().anyMatch(position -> isSameBlock(position, location));
    }

    /**
     * Initial load. Safe to call on startup.
     */
    public @NotNull CompletableFuture<Void> loadAsync() {
        return fetchFromDatabase()
                .thenAccept(locations -> {
                    cachedLocations.clear();
                    cachedLocations.addAll(locations);
                    loaded = true;
                    StyledLog.debug(logger, "ScannerManager", "Loaded " + cachedLocations.size() + " scanner location(s).");
                })
                .exceptionally(ex -> {
                    StyledLog.error(logger, "ScannerManager", "Failed to load scanner locations.", ex);
                    return null;
                });
    }

    /**
     * Discards the entire cache and re-fetches from DB.
     */
    public @NotNull CompletableFuture<Void> reloadAsync() {
        loaded = false;
        cachedLocations.clear();
        StyledLog.debug(logger, "ScannerManager", "Reloading scanner locations...");
        return loadAsync();
    }


    /**
     * Registers a new scanner location: inserts into DB and adds to cache.
     *
     * @return the UUID assigned to the new entry.
     */
    public @NotNull CompletableFuture<UUID> registerAsync(@NotNull Location location) {
        if (location.getWorld() == null) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Location has no world.")
            );
        }

        UUID freshUuid = UUID.randomUUID();

        InvestigationScannerLocationEntity row = new InvestigationScannerLocationEntity(
                freshUuid,
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ(),
                location.getWorld().getUID());

        return database.get()
                .update(InvestigationScannerLocationMapper.class, mapper -> mapper.insert(row))
                .thenApply(_ -> {
                    cachedLocations.add(LocationDto.of(row.worldUniqueIdentifier(), row.xCoordinate(), row.yCoordinate(), row.zCoordinate()));
                    return freshUuid;
                })
                .exceptionally(ex -> {
                    StyledLog.error(logger, "ScannerManager", "Failed to register scanner location.", ex);
                    throw new RuntimeException(ex);
                });
    }

    /**
     * Removes the scanner at the given block location: deletes from DB and evicts from cache.
     * @return true if a matching entry was found and deleted, false otherwise.
     */
    public @NotNull CompletableFuture<Boolean> unregisterAsync(@NotNull Location location) {
        if (location.getWorld() == null) {
            return CompletableFuture.completedFuture(false);
        }

        UUID world = location.getWorld().getUID();
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return database.get()
                .write(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(world, x, y, z) > 0)
                .thenApply(deleted -> {
                    if (deleted) {
                        cachedLocations.removeIf(position -> isSameBlock(position, world, x, y, z));
                    }
                    return deleted;
                })
                .exceptionally(ex -> {
                    StyledLog.error(logger, "ScannerManager", "Failed to unregister scanner location.", ex);
                    return false;
                });
    }


    /** Completes on the database's thread, so it only builds plain positions and asks the server nothing. */
    private @NotNull CompletableFuture<List<LocationDto>> fetchFromDatabase() {
        return database.get()
                .query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll)
                .thenApply(rows -> rows.stream()
                        .map(row -> LocationDto.of(row.worldUniqueIdentifier(), row.xCoordinate(), row.yCoordinate(), row.zCoordinate()))
                        .toList());
    }

    /**
     * Each position in its world. A position whose world is not loaded (renamed, removed, not yet
     * loaded) is skipped. The first time a world is found missing, the skips are counted and logged
     * once with the worlds they named; a world already in {@code warnedWorlds} is not logged again.
     */
    static @NotNull List<Location> located(
            @NotNull List<LocationDto> positions,
            @NotNull Function<LocationDto, Optional<Location>> inWorld,
            @NotNull Set<UUID> warnedWorlds,
            @NotNull Logger logger) {
        List<Location> located = new ArrayList<>();
        Set<UUID> missingWorlds = new LinkedHashSet<>();
        int skipped = 0;
        for (LocationDto position : positions) {
            Optional<Location> found = inWorld.apply(position);
            found.ifPresent(located::add);
            if (found.isEmpty()) {
                skipped++;
                missingWorlds.add(position.world());
            }
        }
        if (!warnedWorlds.containsAll(missingWorlds)) {
            warnedWorlds.addAll(missingWorlds);
            StyledLog.warn(logger, "ScannerManager", "Skipped " + skipped + " scanner location row(s) in a world the server"
                    + " does not have loaded: " + missingWorlds + ". Load the world, or delete the rows from InvestigationScannerLocation.");
        }
        return located;
    }

    private boolean isSameBlock(@NotNull LocationDto position, @NotNull Location location) {
        return location.getWorld() != null
                && isSameBlock(position, location.getWorld().getUID(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private boolean isSameBlock(@NotNull LocationDto position, @NotNull UUID world, int x, int y, int z) {
        return position.world().equals(world) && position.x() == x && position.y() == y && position.z() == z;
    }
}
