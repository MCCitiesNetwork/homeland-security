package net.democracycraft.homelandSecurity.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.concurrent.CompletionException;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationRow;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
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
@Testcontainers(disabledWithoutDocker = true)
class DatabaseSessionsIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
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
                mapper -> mapper.insert(new InvestigationScannerLocationRow(UUID.randomUUID(), 11, 64, -23, world))).join();

        int first = database.write(InvestigationScannerLocationMapper.class,
                mapper -> mapper.deleteAt(world, 11, 64, -23)).join();
        int second = database.write(InvestigationScannerLocationMapper.class,
                mapper -> mapper.deleteAt(world, 11, 64, -23)).join();

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
    }

    @Test
    @DisplayName("a batch that fails part-way keeps none of its rows")
    void aFailedBatchKeepsNothing() {
        UUID world = UUID.randomUUID();
        UUID taken = UUID.randomUUID();

        assertThatThrownBy(() -> database.batch(InvestigationScannerLocationMapper.class, mapper -> {
            mapper.insert(new InvestigationScannerLocationRow(UUID.randomUUID(), 31, 70, 5, world));
            mapper.insert(new InvestigationScannerLocationRow(taken, 32, 70, 5, world));
            // The same primary key again: the batch fails when it is sent, at the commit.
            mapper.insert(new InvestigationScannerLocationRow(taken, 33, 70, 5, world));
        }).join()).isInstanceOf(CompletionException.class);

        assertThat(rowsIn(world)).isZero();
    }

    @Test
    @DisplayName("a read inside a batched transaction sees the writes queued before it")
    void aReadInsideABatchSeesItsWrites() {
        UUID world = UUID.randomUUID();
        int[] seen = new int[1];

        database.batchTransaction(session -> {
            InvestigationScannerLocationMapper mapper = session.getMapper(InvestigationScannerLocationMapper.class);
            mapper.insert(new InvestigationScannerLocationRow(UUID.randomUUID(), 41, 66, -9, world));
            mapper.insert(new InvestigationScannerLocationRow(UUID.randomUUID(), 42, 66, -9, world));
            seen[0] = (int) mapper.selectAll().stream()
                    .filter(row -> row.worldUniqueIdentifier().equals(world))
                    .count();
        }).join();

        assertThat(seen[0]).isEqualTo(2);
        assertThat(rowsIn(world)).isEqualTo(2);
    }

    private static long rowsIn(UUID world) {
        return database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll)
                .join()
                .stream()
                .filter(row -> row.worldUniqueIdentifier().equals(world))
                .count();
    }
}
