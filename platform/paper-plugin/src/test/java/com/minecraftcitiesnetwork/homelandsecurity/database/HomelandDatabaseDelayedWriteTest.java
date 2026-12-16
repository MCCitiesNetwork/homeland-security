package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.LogRecord;
import org.assertj.core.api.Assertions;


/**
 * Database work that waits first waits on the database's own executor, so closing the database
 * ends the wait instead of leaving the work to run after the plugin has stopped. Nothing here
 * connects, so no server is needed.
 */
class HomelandDatabaseDelayedWriteTest {

    private final Loggers.Recorded recorded = Loggers.recording();
    private final HomelandDatabase database = new HomelandDatabase(
            new PluginSettings.MysqlSettings(true, "127.0.0.1", 1, "unused", "unused", "unused", false),
            List.of(), recorded.logger(), Duration.ofMillis(200));

    @AfterEach
    void close() {
        database.close();
    }

    @Test
    void completesOnceTheDelayHasPassed() throws Exception {
        database.after(Duration.ofMillis(20)).get(5, TimeUnit.SECONDS);
    }

    @Test
    void closingTheDatabaseFailsADelayStillRunningAndRunsNothingAfterIt() throws Exception {
        AtomicBoolean ran = new AtomicBoolean();
        CompletableFuture<Void> elapsed = database.after(Duration.ofMillis(50));
        CompletableFuture<Void> work = elapsed.thenRun(() -> ran.set(true));

        database.close();

        Assertions.assertThat(elapsed).isCancelled();
        Assertions.assertThat(work).isCompletedExceptionally();
        Thread.sleep(150);
        Assertions.assertThat(ran).isFalse();
    }

    @Test
    void theLastWritesRunOnceEveryWriteAndWhatItsCallbackAskedForHaveFinished() throws Exception {
        AtomicBoolean followUpRan = new AtomicBoolean();
        CountDownLatch writing = new CountDownLatch(1);
        // A write still running when the close begins, whose callback asks for one more write: the
        // shape of a property-room claim answered as the server stops.
        database.transaction(session -> {
            writing.countDown();
            pause(150);
        }).thenRun(() -> database.transaction(session -> followUpRan.set(true)));
        Assertions.assertThat(writing.await(5, TimeUnit.SECONDS)).isTrue();

        AtomicBoolean followUpSeenByLastWrites = new AtomicBoolean();
        database.close(() -> followUpSeenByLastWrites.set(followUpRan.get()));

        Assertions.assertThat(followUpSeenByLastWrites).isTrue();
    }

    @Test
    void theLastWritesCanWriteAndWaitForIt() {
        AtomicBoolean written = new AtomicBoolean();

        database.close(() -> database.awaitOnShutdown(database.transaction(session -> written.set(true))));

        Assertions.assertThat(written).isTrue();
    }

    @Test
    void aWaitStillRunningAtCloseIsFailedBeforeTheLastWritesAndNoneStartsAfter() {
        AtomicBoolean retried = new AtomicBoolean();
        CompletableFuture<Void> elapsed = database.after(Duration.ofMinutes(1));
        elapsed.thenRun(() -> retried.set(true));
        List<CompletableFuture<Void>> askedWhileClosing = new ArrayList<>();

        database.close(() -> askedWhileClosing.add(database.after(Duration.ofMillis(1))));

        Assertions.assertThat(elapsed).isCancelled();
        Assertions.assertThat(retried).isFalse();
        Assertions.assertThat(askedWhileClosing.getFirst().exceptionNow()).isInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void lastWritesThatThrowAreLoggedAndTheDatabaseStillCloses() {
        database.close(() -> {
            throw new IllegalStateException("flush failed");
        });

        Assertions.assertThat(recorded.records()).anyMatch(log -> log.getMessage().contains("last writes"));
        Assertions.assertThat(database.after(Duration.ofMillis(1)).exceptionNow()).isInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void aDelayAskedForAfterCloseFailsAtOnce() {
        database.close();

        CompletableFuture<Void> elapsed = database.after(Duration.ofMillis(20));

        Assertions.assertThat(elapsed.exceptionNow()).isInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void aWaitThatAnswersInTimeLeavesNoTimerBehind() throws Exception {
        CompletableFuture<String> answer = new CompletableFuture<>();
        CompletableFuture<String> bounded = database.within(answer, Duration.ofMinutes(5));
        Assertions.assertThat(database.waitingCount()).isEqualTo(1);

        answer.complete("answered");

        Assertions.assertThat(bounded.get(5, TimeUnit.SECONDS)).isEqualTo("answered");
        Assertions.assertThat(database.waitingCount()).isZero();
        Assertions.assertThat(database.scheduledCount()).isZero();
    }

    @Test
    void aWaitCutShortByCloseFailsAsCancelledNotAsATimeout() {
        CompletableFuture<String> bounded = database.within(new CompletableFuture<>(), Duration.ofMinutes(5));

        database.close();

        Assertions.assertThat(bounded).isCancelled();
    }

    @Test
    void aWaitThatRunsOutFailsAsATimeout() {
        CompletableFuture<String> bounded = database.within(new CompletableFuture<>(), Duration.ofMillis(20));

        Assertions.assertThatThrownBy(() -> bounded.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void aWriteDoesNotStartWhileAnEarlierOneIsStillRunning() throws Exception {
        // The second write opens the latch the moment it starts. If the first sees it open, the two ran
        // at once, and two saves of one row could commit the wrong way round.
        CountDownLatch secondStarted = new CountDownLatch(1);
        AtomicBoolean overlapped = new AtomicBoolean();
        List<Integer> order = Collections.synchronizedList(new ArrayList<>());

        CompletableFuture<Void> first = database.transaction(_ -> {
            overlapped.set(awaitOpen(secondStarted));
            order.add(1);
        });
        CompletableFuture<Void> second = database.transaction(_ -> {
            secondStarted.countDown();
            order.add(2);
        });
        CompletableFuture.allOf(first, second).get(10, TimeUnit.SECONDS);

        Assertions.assertThat(overlapped).as("the second write started while the first was running").isFalse();
        Assertions.assertThat(order).containsExactly(1, 2);
    }

    @Test
    void closingFailsTheWritesItCutsOffAndSaysHowMany() throws Exception {
        // One write holds the writer past the wait at close; the one queued behind it never starts.
        // Without the close failing them, both futures would never complete and nothing would be logged.
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Void> running = database.transaction(_ -> holdUntil(started, release));
        CompletableFuture<Void> queued = database.transaction(_ -> { });
        Assertions.assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();

        try {
            database.close();
        } finally {
            release.countDown();
        }

        Assertions.assertThat(queued).isCancelled();
        Assertions.assertThat(running).isCancelled();
        Assertions.assertThat(recorded.records())
                .extracting(LogRecord::getMessage)
                .anySatisfy(message -> Assertions.assertThat(message).contains("2 write(s)"));
    }

    @Test
    void aWriteAskedForAfterClosingFailsItsFutureAndThrowsNothing() {
        database.close();

        CompletableFuture<Void> late = database.transaction(_ -> { });

        Assertions.assertThat(late).isCompletedExceptionally();
        Assertions.assertThatThrownBy(late::get).hasCauseInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void closingAfterEveryWriteFinishedFailsNothingAndSaysNothing() throws Exception {
        database.transaction(_ -> { }).get(5, TimeUnit.SECONDS);

        database.close();

        Assertions.assertThat(recorded.records()).isEmpty();
    }

    @Test
    void aWaitOnTheWayDownGivesUpOnceTheWaitAtCloseHasPassed() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Void> stuck = database.transaction(_ -> holdUntil(started, release));
        try {
            Assertions.assertThatThrownBy(() -> database.awaitOnShutdown(stuck))
                    .isInstanceOf(CompletionException.class)
                    .hasCauseInstanceOf(TimeoutException.class);
        } finally {
            release.countDown();
        }
        stuck.get(5, TimeUnit.SECONDS);
    }

    /** Holds the writer until {@code release} opens, through the interrupt that stopping the writer sends. */
    private static void holdUntil(CountDownLatch started, CountDownLatch release) {
        started.countDown();
        boolean interrupted = false;
        while (release.getCount() > 0) {
            try {
                release.await();
            } catch (InterruptedException stopped) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean awaitOpen(CountDownLatch latch) {
        try {
            return latch.await(300, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
