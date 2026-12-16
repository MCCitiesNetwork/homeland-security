package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.Delays;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.sql.DataSource;
import java.io.Closeable;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * The plugin's MySQL connection pool and its MyBatis mappers, built the way Realty's
 * {@code MariaDatabase} is. Every call runs off the main thread on the database executor.
 * <p>
 * Uses the MySQL driver the server already ships. Nothing fills an entity by matching names: every
 * select of one says which column fills which constructor argument.
 * <p>
 * Which call to use:
 * <ul>
 *   <li>{@link #query} - reads. An autocommit session: each statement sees the database as it is
 *       when that statement runs, so several reads are not one snapshot.</li>
 *   <li>{@link #update}, {@link #write}, {@link #transaction} - writes, in one transaction committed
 *       at the end; a failure rolls all of it back. Statements go one round trip each and return
 *       their row counts, so a write that decides something from its count goes here.</li>
 *   <li>{@link #batch}, {@link #batchTransaction} - many rows. The same one transaction, but the
 *       writes go to the server together, and none returns a row count. A read in between sends
 *       the writes queued before it first, so it sees them.</li>
 * </ul>
 */
public final class HomelandDatabase implements Closeable, Delays {

    private static final @NotNull String DRIVER = "com.mysql.cj.jdbc.Driver";

    /** How long {@link #close} waits for the writes already asked for. */
    private static final @NotNull Duration WRITES_AT_CLOSE = Duration.ofSeconds(10);

    /** What a write the database closed before is failed with, and a wait it cut short. */
    private static final @NotNull String CLOSED_FIRST = "the database closed first";

    /** How a slow-write line names work over several mappers, which has no one mapper to name. */
    private static final @NotNull String TRANSACTION = "a transaction";

    private final @NotNull PooledDataSource dataSource;
    private final @NotNull Configuration configuration;
    private final @NotNull SqlSessionFactory sessionFactory;
    private final @NotNull ScheduledThreadPoolExecutor executor;
    /**
     * Every write, one at a time, in the order it was asked for. A save writes a whole row, so two
     * saves of one record on two threads could commit the wrong way round and leave the older one
     * in the table. Reads stay on {@link #executor}, where many run at once.
     */
    private final @NotNull ExecutorService writer;
    /**
     * Every write asked for and not yet finished, the one running included, so {@link #close} can fail
     * the ones it cuts off rather than strand them.
     */
    private final @NotNull Set<CompletableFuture<?>> writes = ConcurrentHashMap.newKeySet();
    /** Warns of a write that held {@link #writer} too long, or waited too long for it. */
    private final @NotNull SlowWrites slowWrites;
    /**
     * The writes asked for and not yet finished, the one running included. Not {@code writes.size()}:
     * the set is filled after a write is handed to {@link #writer}, and the queue ahead of it is read
     * before that.
     */
    private final @NotNull AtomicInteger writesInFlight = new AtomicInteger();
    /** Guards {@link #running} and {@link #watch}. */
    private final @NotNull Object watchLock = new Object();
    /** The write {@link #writer} is running now, for the watch to look at. */
    private @Nullable Running running;
    /**
     * The one timer that looks at {@link #running}, armed again each time it fires while any write
     * is asked for, and cancelled when none is.
     */
    private @Nullable CompletableFuture<Void> watch;
    /** Every {@link #after} still waiting, so {@link #close} can fail them rather than strand them. */
    private final @NotNull Set<CompletableFuture<Void>> waiting = ConcurrentHashMap.newKeySet();
    /** Set once {@link #close} has begun: from then on no {@link #after} starts a wait. */
    private volatile boolean closing;
    /** Tells of the writes {@link #close} cut off. */
    private final @NotNull Logger logger;
    /** How long {@link #close} waits for the writer, and {@link #awaitOnShutdown} for one write. */
    private final @NotNull Duration writesAtClose;

    public HomelandDatabase(@NotNull PluginSettings.MysqlSettings mysql, @NotNull List<Class<?>> mappers,
                            @NotNull Logger logger) {
        this(mysql, mappers, logger, SlowWrites.standard(logger), WRITES_AT_CLOSE);
    }

    /** {@link #HomelandDatabase(PluginSettings.MysqlSettings, List, Logger)} with the wait at close a test sets. */
    HomelandDatabase(@NotNull PluginSettings.MysqlSettings mysql, @NotNull List<Class<?>> mappers,
                     @NotNull Logger logger, @NotNull Duration writesAtClose) {
        this(mysql, mappers, logger, SlowWrites.standard(logger), writesAtClose);
    }

    /** {@link #HomelandDatabase(PluginSettings.MysqlSettings, List, Logger)} with the slow-write limits a test sets. */
    HomelandDatabase(@NotNull PluginSettings.MysqlSettings mysql, @NotNull List<Class<?>> mappers,
                     @NotNull SlowWrites slowWrites) {
        this(mysql, mappers, slowWrites.logger(), slowWrites, WRITES_AT_CLOSE);
    }

    private HomelandDatabase(@NotNull PluginSettings.MysqlSettings mysql, @NotNull List<Class<?>> mappers,
                             @NotNull Logger logger, @NotNull SlowWrites slowWrites, @NotNull Duration writesAtClose) {
        this.logger = logger;
        this.slowWrites = slowWrites;
        this.writesAtClose = writesAtClose;
        this.dataSource = new PooledDataSource(DRIVER,
                (mysql.database() == null ? jdbcUrl(mysql) : jdbcUrl(mysql, mysql.database()))
                        + "&rewriteBatchedStatements=true&createDatabaseIfNotExist=true",
                mysql.user(), mysql.password());
        this.dataSource.setPoolPingEnabled(true);
        this.dataSource.setPoolPingQuery("SELECT 1");
        this.dataSource.setPoolPingConnectionsNotUsedFor(30_000);

        Environment environment = new Environment("homeland-security", new JdbcTransactionFactory(), dataSource);
        this.configuration = new VendorConfiguration(environment, mappers);
        configuration.getTypeHandlerRegistry().register(UUID.class, UuidStringTypeHandler.class);
        mappers.forEach(configuration::addMapper);
        this.sessionFactory = new SqlSessionFactoryBuilder().build(configuration);

        this.executor = new ScheduledThreadPoolExecutor(4, Thread.ofPlatform()
                .name("HomelandSecurity-Database-", 0)
                .daemon(true)
                .factory());
        this.writer = Executors.newSingleThreadExecutor(Thread.ofPlatform()
                .name("HomelandSecurity-Database-Writer")
                .daemon(true)
                .factory());
        // A delay still running when the database closes is dropped with the executor.
        executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        // A delay ended early, as a lookup that answered inside its time limit ends its limit, leaves the queue.
        executor.setRemoveOnCancelPolicy(true);
    }

    /**
     * A configuration that answers a request for a neutral mapper ({@code FightMapper}) with the
     * registered interface that extends it and carries this engine's SQL
     * ({@code MariaFightMapper}). Callers name only the neutral one, so a second engine is a second
     * list of interfaces and no caller changes.
     * <p>
     * Nothing here maps a column to a component by guessing at names: every select of an entity
     * says which column fills which constructor argument, in {@code @ConstructorArgs}.
     */
    private static final class VendorConfiguration extends Configuration {

        private final @NotNull Map<Class<?>, Class<?>> vendorByContract = new HashMap<>();

        VendorConfiguration(@NotNull Environment environment, @NotNull List<Class<?>> mappers) {
            super(environment);
            mappers.forEach(this::answerFor);
        }

        /** Registers {@code mapper} as the answer for every neutral interface it extends. */
        private void answerFor(@NotNull Class<?> mapper) {
            for (Class<?> contract : mapper.getInterfaces()) {
                Class<?> other = vendorByContract.put(contract, mapper);
                if (other != null) {
                    throw new IllegalArgumentException(contract.getSimpleName() + " has two registered mappers: "
                            + other.getSimpleName() + " and " + mapper.getSimpleName());
                }
            }
        }

        @Override
        public <T> @NotNull T getMapper(@NotNull Class<T> type, @NotNull SqlSession sqlSession) {
            // The registered interface extends the one asked for, so the cast holds.
            return type.cast(super.getMapper(vendorByContract.getOrDefault(type, type), sqlSession));
        }
    }

    /** The server's URL, with no schema. */
    private static @NotNull String jdbcUrl(@NotNull PluginSettings.MysqlSettings mysql) {
        return jdbcUrl(mysql, "");
    }

    /** The URL of the schema {@code database} on the server. */
    private static @NotNull String jdbcUrl(@NotNull PluginSettings.MysqlSettings mysql, @NotNull String database) {
        return "jdbc:mysql://" + mysql.host() + ":" + mysql.port() + "/" + database
                + "?useSSL=" + mysql.useSsl()
                + "&allowPublicKeyRetrieval=true"
                + "&characterEncoding=utf8";
    }

    /**
     * Creates the schema if it is missing, in the character set every table is declared in. The
     * pool's own {@code createDatabaseIfNotExist} would use the server's default instead, so this
     * runs first.
     * <p>
     * A failure is logged and boot goes on. A user allowed into an existing schema but not allowed
     * to create one is refused here even with {@code IF NOT EXISTS}, and the schema is already there.
     */
    public static void createDatabaseIfMissing(@NotNull PluginSettings.MysqlSettings mysql, @NotNull Logger logger) {
        try (Connection connection = DriverManager.getConnection(jdbcUrl(mysql), mysql.user(), mysql.password());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE IF NOT EXISTS `" + mysql.database().replace("`", "``")
                    + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException exception) {
            StyledLog.error(logger, "Database", "Failed to create database '" + mysql.database()
                    + "'. Check credentials and privileges.", exception);
        }
    }

    /**
     * Runs {@code schema/tables.sql} off the main thread: every table, parents before children,
     * each {@code CREATE TABLE IF NOT EXISTS}. Runs after the migrations.
     */
    public @NotNull CompletableFuture<Void> createTables() {
        List<String> statements = SchemaScript.statements();
        // Autocommit: MySQL and MariaDB commit each CREATE TABLE as it runs, so a transaction
        // around them would roll nothing back.
        return CompletableFuture.runAsync(() -> {
                    try (SqlSession session = sessionFactory.openSession(true);
                         Statement statement = session.getConnection().createStatement()) {
                        for (String ddl : statements) {
                            statement.execute(ddl);
                        }
                    } catch (SQLException exception) {
                        throw new IllegalStateException("Could not run " + SchemaScript.RESOURCE, exception);
                    }
                }, executor)
                .thenRun(() -> StyledLog.debug(logger, "Database", "All database tables created successfully."))
                .exceptionally(exception -> {
                    StyledLog.error(logger, "Database", "Failed to create the database tables", exception);
                    throw new RuntimeException("Failed to create the database tables", exception);
                });
    }

    public @NotNull DataSource dataSource() {
        return dataSource;
    }

    /** The MyBatis configuration every session is opened from. Tests read the mapped statements off it. */
    public @NotNull Configuration configuration() {
        return configuration;
    }

    /** Reads through a mapper off the main thread. */
    public <M, T> @NotNull CompletableFuture<T> query(@NotNull Class<M> mapper, @NotNull Function<M, T> read) {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSession session = sessionFactory.openSession(true)) {
                return read.apply(session.getMapper(mapper));
            }
        }, executor);
    }

    /** Reads through several mappers off the main thread. */
    public <T> @NotNull CompletableFuture<T> query(@NotNull Function<SqlSession, T> read) {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSession session = sessionFactory.openSession(true)) {
                return read.apply(session);
            }
        }, executor);
    }

    /** Writes through a mapper off the main thread, committed as one transaction. */
    public <M> @NotNull CompletableFuture<Void> update(@NotNull Class<M> mapper, @NotNull Consumer<M> write) {
        return run(ExecutorType.SIMPLE, mapper.getSimpleName(), session -> write.accept(session.getMapper(mapper)));
    }

    /**
     * {@link #update} that answers with what the write returned, such as the rows a delete removed,
     * once it is committed.
     */
    public <M, T> @NotNull CompletableFuture<T> write(@NotNull Class<M> mapper, @NotNull Function<M, T> write) {
        return call(ExecutorType.SIMPLE, mapper.getSimpleName(), session -> write.apply(session.getMapper(mapper)));
    }

    /**
     * Writes many rows through a mapper as one JDBC batch in one transaction, off the main thread.
     * The rows go to the server together, not one round trip each. A batched statement returns no
     * row count, so a write that reads its own count belongs in {@link #update}.
     */
    public <M> @NotNull CompletableFuture<Void> batch(@NotNull Class<M> mapper, @NotNull Consumer<M> write) {
        return run(ExecutorType.BATCH, mapper.getSimpleName(), session -> write.accept(session.getMapper(mapper)));
    }

    /** Runs several mappers' writes in one transaction, off the main thread. */
    public @NotNull CompletableFuture<Void> transaction(@NotNull Consumer<SqlSession> work) {
        return run(ExecutorType.SIMPLE, TRANSACTION, work);
    }

    private @NotNull CompletableFuture<Void> run(@NotNull ExecutorType type, @NotNull String label,
                                                 @NotNull Consumer<SqlSession> work) {
        return call(type, label, session -> {
            work.accept(session);
            return null;
        });
    }

    /**
     * One transaction: committed when {@code work} returns, rolled back when it throws or the commit
     * fails. Transactions run one after another, in the order they were asked for, so the last save
     * of a record is the one the table keeps. {@code work} must not wait on another write: it is the
     * only one running. A write asked for after the database has closed fails the future it returns, as
     * {@link #after} does, and is never thrown at the caller.
     * <p>
     * How long it waited for the writer and how long it held it are told to {@link #slowWrites}, under
     * {@code label}: the mapper it went through, or {@link #TRANSACTION} for work over several.
     */
    private <T> @NotNull CompletableFuture<T> call(@NotNull ExecutorType type, @NotNull String label,
                                                   @NotNull Function<SqlSession, T> work) {
        long askedAt = slowWrites.now();
        int queuedAhead = writesInFlight.getAndIncrement();
        CompletableFuture<T> write;
        try {
            write = CompletableFuture.supplyAsync(() -> {
                long startedAt = slowWrites.now();
                slowWrites.waited(label, startedAt - askedAt, queuedAhead);
                Running now = startWatching(label, startedAt);
                try (SqlSession session = sessionFactory.openSession(type, false)) {
                    T result = work.apply(session);
                    session.commit();
                    return result;
                } finally {
                    int waitingBehind = writesInFlight.decrementAndGet();
                    boolean toldWhileRunning = stopWatching(now, waitingBehind == 0);
                    long ranFor = slowWrites.now() - startedAt;
                    if (toldWhileRunning) {
                        slowWrites.finished(label, ranFor, waitingBehind);
                    } else {
                        slowWrites.ran(label, ranFor, waitingBehind);
                    }
                }
            }, writer);
        } catch (RejectedExecutionException closed) {
            writesInFlight.decrementAndGet();
            return CompletableFuture.failedFuture(closed);
        }
        writes.add(write);
        write.whenComplete((_, _) -> writes.remove(write));
        return write;
    }

    /**
     * Marks a write as the one running, and arms the watch unless it is armed already. Called on
     * {@link #writer}.
     */
    private @NotNull Running startWatching(@NotNull String label, long startedAt) {
        Running now = new Running(label, startedAt);
        synchronized (watchLock) {
            running = now;
            if (watch == null || watch.isDone()) {
                watch = armWatch();
            }
        }
        return now;
    }

    /**
     * Clears the running write, and cancels the watch when no write is asked for, which takes its
     * timer off the queue. Called on {@link #writer}.
     *
     * @return whether the watch told of this write while it ran
     */
    private boolean stopWatching(@NotNull Running finished, boolean nothingAskedFor) {
        synchronized (watchLock) {
            if (running == finished) {
                running = null;
            }
            if (nothingAskedFor && watch != null) {
                watch.cancel(false);
                watch = null;
            }
            return finished.told;
        }
    }

    /**
     * The watch: one timer, armed again each time it fires, that warns while the running write is
     * past the limit. The warning from {@link SlowWrites#ran} comes only when a write returns, so a
     * write that never does would log nothing while every save queued behind it went unsaved. The
     * wait is the database's own {@link #after}, on its executor and not on {@link #writer}, so a
     * wedged writer cannot hold it up, and it ends with the database.
     */
    private @NotNull CompletableFuture<Void> armWatch() {
        CompletableFuture<Void> next = after(slowWrites.watchEvery());
        next.thenRun(() -> lookAtTheRunningWrite(next));
        return next;
    }

    private void lookAtTheRunningWrite(@NotNull CompletableFuture<Void> fired) {
        synchronized (watchLock) {
            // Cancelled or replaced meanwhile: the watch that is armed now does the looking.
            if (watch != fired) {
                return;
            }
            Running now = running;
            if (now != null && slowWrites.stillRunning(now.label, slowWrites.now() - now.startedAt,
                    Math.max(0, writesInFlight.get() - 1))) {
                now.told = true;
            }
            watch = armWatch();
        }
    }

    /** A write while it runs. Read and changed only under {@link #watchLock}. */
    private static final class Running {

        private final @NotNull String label;
        private final long startedAt;
        private boolean told;

        Running(@NotNull String label, long startedAt) {
            this.label = label;
            this.startedAt = startedAt;
        }
    }

    /** The writes asked for and not yet finished, the running one included. For tests. */
    int writesInFlight() {
        return writesInFlight.get();
    }

    /**
     * {@link #transaction} with the writes sent as JDBC batches, so many rows through one mapper go
     * to the server together. A read flushes the writes before it, so it sees them. A batched write
     * returns no row count.
     */
    public @NotNull CompletableFuture<Void> batchTransaction(@NotNull Consumer<SqlSession> work) {
        return run(ExecutorType.BATCH, TRANSACTION, work);
    }

    /**
     * Completes on the database's own executor once {@code delay} has passed, for database work that
     * has to wait first: chain the work on with {@code thenCompose}. Nothing outlives the database:
     * a delay still running when it closes fails with a {@link CancellationException} (so it reads as
     * cancelled), and one asked for after it has closed fails at once. Completing the returned future
     * early, as {@code within} does when its future answers first, takes the timer off the executor.
     */
    @Override
    public @NotNull CompletableFuture<Void> after(@NotNull Duration delay) {
        if (closing) {
            return CompletableFuture.failedFuture(new RejectedExecutionException(CLOSED_FIRST));
        }
        CompletableFuture<Void> elapsed = new CompletableFuture<>();
        waiting.add(elapsed);
        elapsed.whenComplete((_, _) -> waiting.remove(elapsed));
        try {
            ScheduledFuture<?> timer = executor.schedule(() -> elapsed.complete(null), delay.toNanos(),
                    TimeUnit.NANOSECONDS);
            elapsed.whenComplete((_, _) -> timer.cancel(false));
        } catch (RejectedExecutionException closed) {
            elapsed.completeExceptionally(closed);
        }
        return elapsed;
    }

    /**
     * Waits on the way down for a write asked for there, for no longer than {@link #close} waits for
     * the writer, so a database that has stopped answering cannot hold the server's shutdown.
     *
     * @throws CompletionException when the write failed, or had not finished in time
     */
    public void awaitOnShutdown(@NotNull CompletableFuture<?> write) {
        try {
            write.get(writesAtClose.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new CompletionException(interrupted);
        } catch (ExecutionException failed) {
            throw new CompletionException(failed.getCause());
        } catch (TimeoutException late) {
            throw new CompletionException("the write had not finished after " + writesAtClose.toSeconds() + "s", late);
        }
    }

    /** How many {@link #after} waits are still running. For tests. */
    int waitingCount() {
        return waiting.size();
    }

    /** How many timers the executor still holds. For tests. */
    int scheduledCount() {
        return executor.getQueue().size();
    }

    /**
     * Sees every statement that sessions opened after this call run. Tests use it to count queries;
     * production adds none.
     */
    public void addInterceptor(@NotNull Interceptor interceptor) {
        configuration.addInterceptor(interceptor);
    }

    @Override
    public void close() {
        close(() -> { });
    }

    /**
     * Closes the database, running {@code lastWrites} at the one moment nothing else can write: every
     * wait has been failed, so no retry starts again, and every write asked for has finished, with
     * whatever its own callbacks asked for in turn. What {@code lastWrites} stores therefore cannot be
     * followed by something it missed. It runs on the caller's thread and may write, and wait for its
     * writes with {@link #awaitOnShutdown}. The quiet is waited for no longer than {@link #close} waits
     * for the writer; past that, {@code lastWrites} runs anyway.
     */
    public void close(@NotNull Runnable lastWrites) {
        CancellationException closed = new CancellationException(CLOSED_FIRST);
        closing = true;
        List.copyOf(waiting).forEach(elapsed -> elapsed.completeExceptionally(closed));
        if (!awaitQuiet()) {
            StyledLog.warn(logger, "Database", "Writes were still being asked for " + writesAtClose.toSeconds()
                    + "s after the database was asked to close; the last writes run now regardless.");
        }
        try {
            lastWrites.run();
        } catch (RuntimeException failed) {
            StyledLog.error(logger, "Database", "The last writes before the database closed failed", failed);
        }
        executor.shutdown();
        writer.shutdown();
        // The writes already asked for are let through before the connections go. Bounded, so a
        // database that has stopped answering cannot hold the server's shutdown.
        try {
            if (!writer.awaitTermination(writesAtClose.toNanos(), TimeUnit.NANOSECONDS)) {
                writer.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
        failWritesCutOff(closed);
        waiting.forEach(elapsed -> elapsed.completeExceptionally(closed));
        dataSource.forceCloseAll();
    }

    /**
     * Waits until no write is asked for. The writer runs one task at a time, in order, and a write's
     * callbacks run on it as the write completes, so an empty task that has run means every write
     * before it has finished, callbacks and all. One always runs: a write leaves the count just
     * before its callbacks run. A callback may ask for another write, so it is asked again until none
     * is left.
     *
     * @return whether the writer went quiet within {@link #writesAtClose}; a writer already closed is quiet
     */
    private boolean awaitQuiet() {
        long deadline = System.nanoTime() + writesAtClose.toNanos();
        do {
            long left = deadline - System.nanoTime();
            if (left <= 0) {
                return false;
            }
            try {
                writer.submit(() -> { }).get(left, TimeUnit.NANOSECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            } catch (RejectedExecutionException alreadyClosed) {
                return true;
            } catch (ExecutionException | TimeoutException notQuiet) {
                return false;
            }
        } while (writesInFlight.get() > 0);
        return true;
    }

    /**
     * Fails every write the writer had not finished when it was stopped, the one it was running and
     * those still queued, which {@link ExecutorService#shutdownNow} drops without completing. Each
     * caller then hears that its write may not have been saved, and the console is told how many.
     */
    private void failWritesCutOff(@NotNull CancellationException closed) {
        long cutOff = List.copyOf(writes).stream()
                .filter(write -> write.completeExceptionally(closed))
                .count();
        if (cutOff > 0) {
            StyledLog.error(logger, "Database", cutOff + " write(s) were still queued or running when the database"
                    + " closed, " + writesAtClose.toSeconds() + "s after it was asked to. They may not have been saved.");
        }
    }
}
