package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationMapper;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class InvestigationScannerLocations {

    /**
     * Looked up on each use, not resolved once.
     * <p>
     * This is built during {@code onEnable} and the database is not started until {@code lateInit},
     * so there is no database to hold at construction time. Taking one by value here would throw on
     * startup; taking the whole plugin was how that was avoided before.
     */
    private final Supplier<HomelandDatabase> database;

    private final ComponentLogger logger;

    private final CopyOnWriteArrayList<Location> cachedLocations = new CopyOnWriteArrayList<>();

    private volatile boolean loaded = false;

    public InvestigationScannerLocations(
            @NotNull Supplier<HomelandDatabase> database,
            @NotNull ComponentLogger logger
    ) {
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Returns an unmodifiable snapshot of the currently cached locations.
     * Never null - returns empty list if not yet loaded.
     */
    public @NotNull @Unmodifiable List<Location> getLocations() {
        return List.copyOf(cachedLocations);
    }

    public boolean isLoaded() {
        return loaded;
    }

    public boolean contains(@NotNull Location location) {
        return cachedLocations.stream().anyMatch(loc -> isSameBlock(loc, location));
    }

    /**
     * Initial load. Safe to call on startup.
     */
    public CompletableFuture<Void> loadAsync() {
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
    public CompletableFuture<Void> reloadAsync() {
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

        InvestigationScannerLocationRow row = new InvestigationScannerLocationRow(
                freshUuid,
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ(),
                location.getWorld().getUID());

        return database.get()
                .update(InvestigationScannerLocationMapper.class, mapper -> mapper.insert(row))
                .thenApply(_ -> {
                    cachedLocations.add(location);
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
        return database.get()
                .write(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(
                        world, location.getBlockX(), location.getBlockY(), location.getBlockZ()) > 0)
                .thenApply(deleted -> {
                    if (deleted) {
                        cachedLocations.removeIf(loc -> isSameBlock(loc, location));
                    }
                    return deleted;
                })
                .exceptionally(ex -> {
                    StyledLog.error(logger, "ScannerManager", "Failed to unregister scanner location.", ex);
                    return false;
                });
    }


    private @NotNull CompletableFuture<List<Location>> fetchFromDatabase() {
        return database.get()
                .query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll)
                .thenApply(rows ->
                        rows.stream()
                                .map(row -> LocationDto.of(
                                        row.worldUniqueIdentifier(),
                                        row.xCoordinate(),
                                        row.yCoordinate(),
                                        row.zCoordinate()
                                ).asBukkitLocation())
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList())
                );
    }

    private boolean isSameBlock(@NotNull Location a, @NotNull Location b) {
        return a.getWorld() != null
                && b.getWorld() != null
                && a.getWorld().getUID().equals(b.getWorld().getUID())
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}