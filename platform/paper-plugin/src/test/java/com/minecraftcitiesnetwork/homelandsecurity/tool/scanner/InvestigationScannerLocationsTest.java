package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * A scanner row always has a world and three coordinates: the table has been {@code NOT NULL} there since V11.
 */
class InvestigationScannerLocationsTest {

    private final List<LogRecord> records = new ArrayList<>();
    // The logger is the JVM's, shared by name, so the handler comes off again after each test.
    private final Logger logger = Loggers.quiet(InvestigationScannerLocationsTest.class.getName());
    private final Handler capture = new Handler() {
        @Override
        public void publish(LogRecord record) {
            records.add(record);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void captureLog() {
        logger.addHandler(capture);
    }

    @AfterEach
    void releaseLog() {
        logger.removeHandler(capture);
    }

    @Test
    @DisplayName("a load asks the server for no world, so the database's thread never touches one")
    void loadingResolvesNoWorld() {
        InvestigationScannerLocationMapper mapper = Mockito.mock(InvestigationScannerLocationMapper.class);
        Mockito.when(mapper.selectAll()).thenReturn(List.of(
                new InvestigationScannerLocationEntity(Players.named("a"), 101, 64, -203, Players.OVERWORLD)));
        HomelandDatabase database = Mockito.mock(HomelandDatabase.class);
        Mockito.when(database.query(Mockito.eq(InvestigationScannerLocationMapper.class), anyRead()))
                .thenAnswer(invocation -> {
                    Function<InvestigationScannerLocationMapper, List<InvestigationScannerLocationEntity>> read = invocation.getArgument(1);
                    return CompletableFuture.supplyAsync(() -> read.apply(mapper));
                });
        InvestigationScannerLocations scanners = new InvestigationScannerLocations(
                () -> database, Loggers.quiet(InvestigationScannerLocationsTest.class.getName()));

        scanners.loadAsync().join();

        // With no server running, Bukkit.getWorld throws, and loadAsync swallows a failure. So a load
        // that resolved a world leaves the cache unfilled and fails these two lines.
        Assertions.assertThat(scanners.isLoaded()).isTrue();
        Assertions.assertThat(scanners.storedCount()).isEqualTo(1);
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        Assertions.assertThat(scanners.contains(new Location(world, 101.5, 64.2, -202.9))).isTrue();
        Assertions.assertThat(scanners.contains(new Location(world, 102, 64, -203))).isFalse();
    }

    private static Function<InvestigationScannerLocationMapper, List<InvestigationScannerLocationEntity>> anyRead() {
        return Mockito.any();
    }

    @Test
    @DisplayName("a position in a world that is not loaded is skipped alone, and the skips are logged once with the world")
    void unknownWorldsAreSkippedAndCountedOnce() {
        Location here = Mockito.mock(Location.class);
        List<LocationDto> positions = List.of(
                LocationDto.of(Players.OVERWORLD, 1, 64, 2),
                LocationDto.of(Players.NETHER, 3, 65, 4),
                LocationDto.of(Players.NETHER, 5, 66, 6));
        Function<LocationDto, Optional<Location>> inWorld =
                position -> position.world().equals(Players.OVERWORLD) ? Optional.of(here) : Optional.empty();
        Set<UUID> warnedWorlds = new HashSet<>();
        List<Location> located = InvestigationScannerLocations.located(positions, inWorld, warnedWorlds, logger);
        // Asked again, as each use of the scanners asks: the world was warned of already.
        InvestigationScannerLocations.located(positions, inWorld, warnedWorlds, logger);

        Assertions.assertThat(located).containsExactly(here);
        Assertions.assertThat(records).hasSize(1);
        Assertions.assertThat(records.getFirst().getLevel()).isEqualTo(Level.WARNING);
        Assertions.assertThat(records.getFirst().getMessage())
                .contains("Skipped 2 scanner location row(s)")
                .contains(Players.NETHER.toString());
    }
}
