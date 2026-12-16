package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

/**
 * Warns when a write held the one writer thread too long, or waited too long in its queue. Every write
 * runs on that one thread, so one slow transaction delays every save behind it, and these lines are
 * how an operator sees it happen.
 * <p>
 * Each kind warns at most once per {@link #WARN_EVERY}. A burst of slow writes is one line, and the
 * next line says how many more there were in between.
 */
final class SlowWrites {

    /** A save that holds the writer this long has already delayed every save behind it by as much. */
    static final @NotNull Duration RAN_TOO_LONG = Duration.ofSeconds(2);

    /** A save that waits this long has left a player's change unsaved long enough for a crash to lose it. */
    static final @NotNull Duration WAITED_TOO_LONG = Duration.ofSeconds(5);

    /** One line a minute is enough to see a slow database, and few enough that a burst cannot flood the console. */
    static final @NotNull Duration WARN_EVERY = Duration.ofMinutes(1);

    /**
     * How often the running write is looked at while any write is asked for, so one past
     * {@link #RAN_TOO_LONG} is told of within this much more.
     */
    static final @NotNull Duration WATCH_EVERY = Duration.ofMillis(500);

    private final @NotNull Logger logger;
    private final @NotNull LongSupplier nanoTime;
    private final @NotNull Duration watchEvery;
    private final @NotNull Limit ran;
    private final @NotNull Limit finished;
    private final @NotNull Limit waited;

    SlowWrites(@NotNull Logger logger, @NotNull Duration ranTooLong, @NotNull Duration waitedTooLong,
               @NotNull Duration warnEvery, @NotNull Duration watchEvery, @NotNull LongSupplier nanoTime) {
        this.logger = logger;
        this.nanoTime = nanoTime;
        this.watchEvery = watchEvery;
        this.ran = new Limit(ranTooLong.toNanos(), warnEvery.toNanos());
        this.finished = new Limit(ranTooLong.toNanos(), warnEvery.toNanos());
        this.waited = new Limit(waitedTooLong.toNanos(), warnEvery.toNanos());
    }

    /** The thresholds the plugin runs with, on the system clock. */
    static @NotNull SlowWrites standard(@NotNull Logger logger) {
        return new SlowWrites(logger, RAN_TOO_LONG, WAITED_TOO_LONG, WARN_EVERY, WATCH_EVERY, System::nanoTime);
    }

    /** The logger the warnings go to. */
    @NotNull Logger logger() {
        return logger;
    }

    /** How often the running write is looked at, for {@link #stillRunning}. */
    @NotNull Duration watchEvery() {
        return watchEvery;
    }

    /** Now, on the clock both measurements are read from. */
    long now() {
        return nanoTime.getAsLong();
    }

    /**
     * A write ran for {@code nanos}, and {@code waitingBehind} writes were queued when it finished.
     *
     * @param label what the write went through: its mapper, or "a transaction"
     */
    synchronized void ran(@NotNull String label, long nanos, int waitingBehind) {
        ran.over(nanos, now(), true).thenWarn(more -> StyledLog.warn(logger, "Database",
                "A write (" + label + ") ran for " + seconds(nanos) + ", and " + waitingBehind
                        + " more waited behind it on the one writer thread." + more));
    }

    /**
     * A write has been running for {@code nanos} and has not finished, with {@code waitingBehind}
     * writes queued behind it. Told while it runs, and again while it goes on running, so a write
     * that never returns is still seen and the queue behind it can be watched growing: the line from
     * {@link #ran} comes only when it does. Limited with {@link #ran}, but a look that is kept quiet
     * is not counted as one more write over the limit: the watch looks at the same write many times,
     * and the write is counted once, when it finishes.
     *
     * @param label what the write went through: its mapper, or "a transaction"
     * @return whether a line was written
     */
    synchronized boolean stillRunning(@NotNull String label, long nanos, int waitingBehind) {
        return ran.over(nanos, now(), false).thenWarn(more -> StyledLog.warn(logger, "Database",
                "A write (" + label + ") is still running after " + seconds(nanos) + ", and " + writes(waitingBehind)
                        + " waiting behind it on the one writer thread." + more));
    }

    /**
     * A write {@link #stillRunning} told of has finished after {@code nanos}, with {@code waitingBehind}
     * writes queued behind it. It has a limit of its own, so the end of a wedge is seen even when
     * the lines about it running used up {@link #ran}'s.
     *
     * @param label what the write went through: its mapper, or "a transaction"
     */
    synchronized void finished(@NotNull String label, long nanos, int waitingBehind) {
        finished.over(nanos, now(), true).thenWarn(more -> StyledLog.warn(logger, "Database",
                "A write (" + label + ") finished after " + seconds(nanos) + ", with " + writes(waitingBehind)
                        + " waiting behind it." + more));
    }

    /**
     * A write waited {@code nanos} in the queue before it ran, and {@code queuedAhead} writes were
     * queued ahead of it when it was asked for.
     *
     * @param label what the write went through: its mapper, or "a transaction"
     */
    synchronized void waited(@NotNull String label, long nanos, int queuedAhead) {
        waited.over(nanos, now(), true).thenWarn(more -> StyledLog.warn(logger, "Database",
                "A write (" + label + ") waited " + seconds(nanos) + " before it ran, with " + writes(queuedAhead)
                        + " ahead of it." + more));
    }

    private static @NotNull String writes(int count) {
        return count == 1 ? "1 write" : count + " writes";
    }

    private static @NotNull String seconds(long nanos) {
        return String.format(Locale.ROOT, "%.1f s", nanos / 1_000_000_000.0);
    }

    /** One threshold and when it may next warn. Read and changed only under the outer lock. */
    private static final class Limit {

        private final long thresholdNanos;
        private final long everyNanos;
        private boolean warnedOnce;
        private long nextWarnNanos;
        private int skipped;

        Limit(long thresholdNanos, long everyNanos) {
            this.thresholdNanos = thresholdNanos;
            this.everyNanos = everyNanos;
        }

        /**
         * Whether a measurement of {@code nanos} taken at {@code now} is to be warned of now.
         *
         * @param counted whether one kept quiet counts toward the next line's "more"
         */
        @NotNull Verdict over(long nanos, long now, boolean counted) {
            if (nanos < thresholdNanos) {
                return Verdict.QUIET;
            }
            if (warnedOnce && now - nextWarnNanos < 0) {
                if (counted) {
                    skipped++;
                }
                return Verdict.QUIET;
            }
            warnedOnce = true;
            nextWarnNanos = now + everyNanos;
            int since = skipped;
            skipped = 0;
            return new Verdict(true, since);
        }
    }

    /** Whether to warn, and how many over the threshold were not warned of since the last line. */
    private record Verdict(boolean warn, int skipped) {

        static final @NotNull Verdict QUIET = new Verdict(false, 0);

        /** Writes the line when it is to be warned of, and says whether it was. */
        boolean thenWarn(@NotNull Consumer<String> line) {
            if (warn) {
                line.accept(skipped == 0 ? "" : " " + skipped + " more were over the same limit since the last line.");
            }
            return warn;
        }
    }
}
