package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.data.config.PluginSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Database work that waits first waits on the database's own executor, so closing the database
 * ends the wait instead of leaving the work to run after the plugin has stopped. Nothing here
 * connects, so no server is needed.
 */
class HomelandDatabaseDelayedWriteTest {

    private final HomelandDatabase database = new HomelandDatabase(
            new PluginSettings.MysqlSettings(true, "127.0.0.1", 1, "unused", "unused", "unused", false),
            List.of());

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

        assertThat(elapsed).isCancelled();
        assertThat(work).isCompletedExceptionally();
        Thread.sleep(150);
        assertThat(ran).isFalse();
    }

    @Test
    void aDelayAskedForAfterCloseFailsAtOnce() {
        database.close();

        CompletableFuture<Void> elapsed = database.after(Duration.ofMillis(20));

        assertThat(elapsed.exceptionNow()).isInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void aWaitThatAnswersInTimeLeavesNoTimerBehind() throws Exception {
        CompletableFuture<String> answer = new CompletableFuture<>();
        CompletableFuture<String> bounded = database.within(answer, Duration.ofMinutes(5));
        assertThat(database.waitingCount()).isEqualTo(1);

        answer.complete("answered");

        assertThat(bounded.get(5, TimeUnit.SECONDS)).isEqualTo("answered");
        assertThat(database.waitingCount()).isZero();
        assertThat(database.scheduledCount()).isZero();
    }

    @Test
    void aWaitCutShortByCloseFailsAsCancelledNotAsATimeout() {
        CompletableFuture<String> bounded = database.within(new CompletableFuture<>(), Duration.ofMinutes(5));

        database.close();

        assertThat(bounded).isCancelled();
    }

    @Test
    void aWaitThatRunsOutFailsAsATimeout() {
        CompletableFuture<String> bounded = database.within(new CompletableFuture<>(), Duration.ofMillis(20));

        assertThatThrownBy(() -> bounded.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(TimeoutException.class);
    }
}
