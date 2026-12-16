package com.minecraftcitiesnetwork.homelandsecurity.database;

import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMapper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocationEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * What each kind of {@link HomelandDatabase} call promises about its transaction, in a real MySQL.
 * <p>
 * Callers lean on these without saying so: the property room hands belongings over only when its
 * delete removed a row, and a case save marks its rows stored only once the batch commits. A
 * transaction that kept half its writes, or a count that was never the real one, would break both
 * silently.
 */
@Testcontainers
class DatabaseSessionsIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
    }

    @AfterAll
    static void disconnect() {
        database.close();
    }

    @Test
    @DisplayName("a write answers with its row count, once committed")
    void aWriteAnswersWithItsCount() {
        UUID world = UUID.randomUUID();
        database.update(InvestigationScannerLocationMapper.class,
                mapper -> mapper.insert(new InvestigationScannerLocationEntity(UUID.randomUUID(), 11, 64, -23, world))).join();

        int first = database.write(InvestigationScannerLocationMapper.class,
                mapper -> mapper.deleteAt(world, 11, 64, -23)).join();
        int second = database.write(InvestigationScannerLocationMapper.class,
                mapper -> mapper.deleteAt(world, 11, 64, -23)).join();

        Assertions.assertThat(first).isEqualTo(1);
        Assertions.assertThat(second).isZero();
    }

    @Test
    @DisplayName("writes are committed in the order they were asked for")
    void writesKeepTheirOrder() {
        // A save writes a whole row. Two saves of one record, asked for a moment apart, each ran
        // on whichever thread was free, so the older one could commit last and put its stale
        // level back: on the live server two charges filed together left a player at 2, with a
        // history that said 3. Nothing waits between these writes, as nothing does in a game.
        List<UUID> players = Stream.generate(UUID::randomUUID).limit(8).toList();
        List<CriminalRecordEntity> ran = Collections.synchronizedList(new ArrayList<>());
        List<CompletableFuture<Void>> writes = players.stream()
                .flatMap(player -> IntStream.rangeClosed(1, 25)
                        .mapToObj(level -> new CriminalRecordEntity(player, level, 1_795_000_000_000L)))
                .map(row -> database.update(CriminalRecordMapper.class, mapper -> {
                    ran.add(row);
                    mapper.upsert(row);
                }))
                .toList();
        CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new)).join();

        // The order the writes ran in, read off the writer, and not what they happened to leave behind.
        Map<UUID, List<Integer>> levelsByPlayer = ran.stream().collect(Collectors.groupingBy(
                CriminalRecordEntity::playerUniqueIdentifier,
                Collectors.mapping(CriminalRecordEntity::wantedLevel, Collectors.toList())));
        Assertions.assertThat(levelsByPlayer).containsOnlyKeys(players);
        Assertions.assertThat(levelsByPlayer.values())
                .as("the levels written for each player, in the order they ran")
                .allSatisfy(levels -> Assertions.assertThat(levels).isEqualTo(IntStream.rangeClosed(1, 25).boxed().toList()));
        // And what the table kept is the last of each player's writes.
        Assertions.assertThat(database.query(CriminalRecordMapper.class, CriminalRecordMapper::selectWanted).join())
                .filteredOn(stored -> players.contains(stored.playerUniqueIdentifier()))
                .as("the level each player's row holds")
                .hasSize(8)
                .allSatisfy(stored -> Assertions.assertThat(stored.wantedLevel()).isEqualTo(25));
    }

    @Test
    @DisplayName("a batch that fails part-way keeps none of its rows")
    void aFailedBatchKeepsNothing() {
        UUID world = UUID.randomUUID();
        UUID taken = UUID.randomUUID();

        Assertions.assertThatThrownBy(() -> database.batch(InvestigationScannerLocationMapper.class, mapper -> {
            mapper.insert(new InvestigationScannerLocationEntity(UUID.randomUUID(), 31, 70, 5, world));
            mapper.insert(new InvestigationScannerLocationEntity(taken, 32, 70, 5, world));
            // The same primary key again: the batch fails when it is sent, at the commit.
            mapper.insert(new InvestigationScannerLocationEntity(taken, 33, 70, 5, world));
        }).join()).isInstanceOf(CompletionException.class);

        Assertions.assertThat(rowsIn(world)).isZero();
    }

    @Test
    @DisplayName("a read inside a batched transaction sees the writes queued before it")
    void aReadInsideABatchSeesItsWrites() {
        UUID world = UUID.randomUUID();
        int[] seen = new int[1];

        database.batchTransaction(session -> {
            InvestigationScannerLocationMapper mapper = session.getMapper(InvestigationScannerLocationMapper.class);
            mapper.insert(new InvestigationScannerLocationEntity(UUID.randomUUID(), 41, 66, -9, world));
            mapper.insert(new InvestigationScannerLocationEntity(UUID.randomUUID(), 42, 66, -9, world));
            seen[0] = (int) mapper.selectAll().stream()
                    .filter(row -> row.worldUniqueIdentifier().equals(world))
                    .count();
        }).join();

        Assertions.assertThat(seen[0]).isEqualTo(2);
        Assertions.assertThat(rowsIn(world)).isEqualTo(2);
    }

    private static long rowsIn(UUID world) {
        return database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll)
                .join()
                .stream()
                .filter(row -> row.worldUniqueIdentifier().equals(world))
                .count();
    }
}
