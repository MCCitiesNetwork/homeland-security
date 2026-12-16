package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.IntStream;

/**
 * Every write runs on one thread, so a slow one delays all behind it. The database warns of a write that
 * held that thread too long and of one that waited too long for it, and a burst is one line. Nothing here
 * connects: a transaction that runs no statement never takes a connection.
 */
class SlowWritesTest {

    private static final PluginSettings.MysqlSettings NOWHERE =
            new PluginSettings.MysqlSettings(true, "127.0.0.1", 1, "unused", "unused", "unused", false);

    private final List<String> warnings = Collections.synchronizedList(new ArrayList<>());
    private final Logger logger = capturing();

    // The level is global state that other tests write, so this one sets what it needs.
    @BeforeEach
    void warnLevel() {
        StyledLog.configure(logger, "warn");
    }

    @AfterEach
    void restoreTheDefaultLevel() {
        StyledLog.configure(logger, "");
    }

    @Test
    void aWriteThatRanTooLongIsWarnedOfOnceWithHowLongItRan() throws Exception {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        // The watch never fires here: the write's own finish is the one line.
        SlowWrites limits = new SlowWrites(logger, Duration.ofMillis(100), Duration.ofHours(1), Duration.ofHours(1),
                Duration.ofHours(1), clock::get);
        HomelandDatabase database = new HomelandDatabase(NOWHERE, List.of(), limits);
        try {
            database.transaction(_ -> { }).get(5, TimeUnit.SECONDS);
            Assertions.assertThat(warnings).as("a quick write").isEmpty();

            database.transaction(_ -> clock.addAndGet(Duration.ofMillis(300).toNanos())).get(5, TimeUnit.SECONDS);
        } finally {
            database.close();
        }

        Assertions.assertThat(warnings).singleElement().satisfies(line -> Assertions.assertThat(line)
                .contains("A write (a transaction) ran for 0.3 s")
                .contains("and 0 more waited behind it"));
    }

    @Test
    void writesHeldBehindABlockedOneAreOneLineNamingTheQueue() throws Exception {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        SlowWrites limits = new SlowWrites(logger, Duration.ofHours(1), Duration.ofMillis(100), Duration.ofHours(1),
                Duration.ofHours(1), clock::get);
        HomelandDatabase database = new HomelandDatabase(NOWHERE, List.of(), limits);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            CompletableFuture<Void> blocking = database.transaction(_ -> {
                started.countDown();
                await(release);
            });
            // Running before the clock moves, so only the writes behind it waited.
            Assertions.assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            List<CompletableFuture<Void>> behind = IntStream.range(0, 5)
                    .mapToObj(_ -> database.transaction(_ -> { }))
                    .toList();
            clock.addAndGet(Duration.ofMillis(300).toNanos());
            release.countDown();
            CompletableFuture.allOf(blocking, CompletableFuture.allOf(behind.toArray(CompletableFuture[]::new)))
                    .get(5, TimeUnit.SECONDS);
        } finally {
            database.close();
        }

        // The first held behind the blocked write warns; the four after it are inside the same minute.
        Assertions.assertThat(warnings).singleElement().satisfies(line -> Assertions.assertThat(line)
                .contains("A write (a transaction) waited 0.3 s")
                .contains("with 1 write ahead of it"));
    }

    @Test
    void aWriteStillRunningPastTheLimitIsWarnedOfWhileItRuns() throws Exception {
        SlowWrites limits = new SlowWrites(logger, Duration.ofMillis(100), Duration.ofHours(1), Duration.ofHours(1),
                Duration.ofMillis(20), System::nanoTime);
        HomelandDatabase database = new HomelandDatabase(NOWHERE, List.of(), limits);
        CountDownLatch release = new CountDownLatch(1);
        try {
            CompletableFuture<Void> wedged = database.transaction(_ -> await(release));
            CompletableFuture<Void> behind = database.transaction(_ -> { });
            long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (warnings.isEmpty() && System.nanoTime() < deadline) {
                sleep(10);
            }

            // Told before the write has returned: the line a finished write sends cannot come yet.
            Assertions.assertThat(wedged).isNotDone();
            Assertions.assertThat(database.writesInFlight()).isEqualTo(2);
            Assertions.assertThat(warnings).singleElement().satisfies(line -> Assertions.assertThat(line)
                    .contains("A write (a transaction) is still running after")
                    .contains("and 1 write waiting behind it"));

            release.countDown();
            CompletableFuture.allOf(wedged, behind).get(5, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            database.close();
        }

        // It finished after being warned of, so its end is told as the end of the wedge.
        Assertions.assertThat(warnings).hasSize(2);
        Assertions.assertThat(warnings.get(1)).contains("A write (a transaction) finished after");
    }

    @Test
    void aWriteThatGoesOnRunningIsToldOfAgainWithTheQueueAsItIsNow() throws Exception {
        SlowWrites limits = new SlowWrites(logger, Duration.ofMillis(100), Duration.ofHours(1), Duration.ofMillis(50),
                Duration.ofMillis(20), System::nanoTime);
        HomelandDatabase database = new HomelandDatabase(NOWHERE, List.of(), limits);
        CountDownLatch release = new CountDownLatch(1);
        try {
            CompletableFuture<Void> wedged = database.transaction(_ -> await(release));
            waitForWarning(line -> true);
            CompletableFuture<Void> behind = database.transaction(_ -> { });
            waitForWarning(line -> line.contains("and 1 write waiting"));

            Assertions.assertThat(wedged).isNotDone();
            Assertions.assertThat(warnings.getFirst()).contains("is still running after").contains("and 0 writes waiting");
            Assertions.assertThat(warnings.getLast()).contains("is still running after").contains("and 1 write waiting");
            // The watch looked many times between the two lines; that is one write, not many more.
            Assertions.assertThat(new ArrayList<>(warnings)).noneMatch(line -> line.contains("more were over"));

            release.countDown();
            CompletableFuture.allOf(wedged, behind).get(5, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            database.close();
        }
    }

    @Test
    void aQuickWriteLeavesNoTimerBehind() throws Exception {
        SlowWrites limits = new SlowWrites(logger, Duration.ofHours(1), Duration.ofHours(1), Duration.ofHours(1),
                Duration.ofHours(1), System::nanoTime);
        HomelandDatabase database = new HomelandDatabase(NOWHERE, List.of(), limits);
        try {
            database.transaction(_ -> { }).get(5, TimeUnit.SECONDS);

            Assertions.assertThat(database.scheduledCount()).isZero();
            Assertions.assertThat(database.waitingCount()).isZero();
        } finally {
            database.close();
        }
    }

    @Test
    void theLineAfterAQuietSpellCountsWhatWasNotWarnedOf() {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        SlowWrites limits = new SlowWrites(logger, Duration.ofSeconds(2), Duration.ofSeconds(5), Duration.ofMinutes(1),
                Duration.ofHours(1), clock::get);
        long slow = Duration.ofSeconds(3).toNanos();

        limits.ran("FightMapper", slow, 4);
        limits.ran("FightMapper", slow, 3);
        limits.ran("FightMapper", slow, 2);
        limits.ran("FightMapper", Duration.ofSeconds(1).toNanos(), 1);
        Assertions.assertThat(warnings).hasSize(1);

        clock.addAndGet(Duration.ofSeconds(61).toNanos());
        limits.ran("AttackMapper", slow, 0);

        Assertions.assertThat(warnings).containsExactly(
                "[Database] A write (FightMapper) ran for 3.0 s, and 4 more waited behind it on the one writer thread.",
                "[Database] A write (AttackMapper) ran for 3.0 s, and 0 more waited behind it on the one writer thread."
                        + " 2 more were over the same limit since the last line.");
    }

    @Test
    void aWaitAndARunAreLimitedApart() {
        AtomicLong clock = new AtomicLong(1_000_000_000L);
        SlowWrites limits = new SlowWrites(logger, Duration.ofSeconds(2), Duration.ofSeconds(5), Duration.ofMinutes(1),
                Duration.ofHours(1), clock::get);

        limits.ran("FightMapper", Duration.ofSeconds(3).toNanos(), 0);
        limits.waited("FightMapper", Duration.ofSeconds(6).toNanos(), 7);

        Assertions.assertThat(warnings).hasSize(2);
        Assertions.assertThat(warnings.get(1))
                .isEqualTo("[Database] A write (FightMapper) waited 6.0 s before it ran, with 7 writes ahead of it.");
    }

    private Logger capturing() {
        Logger captured = Logger.getLogger("SlowWritesTest-" + System.identityHashCode(this));
        captured.setUseParentHandlers(false);
        captured.addHandler(new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                if (logRecord.getLevel() == Level.WARNING) {
                    warnings.add(logRecord.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return captured;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void waitForWarning(Predicate<String> line) {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!anyWarning(line) && System.nanoTime() < deadline) {
            sleep(10);
        }
    }

    private boolean anyWarning(Predicate<String> line) {
        synchronized (warnings) {
            return warnings.stream().anyMatch(line);
        }
    }

    // Far longer than any poll waits, so a late warning fails as one and not as a write that returned.
    private static void await(CountDownLatch latch) {
        try {
            latch.await(60, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
