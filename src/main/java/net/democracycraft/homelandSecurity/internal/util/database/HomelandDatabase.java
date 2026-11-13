package net.democracycraft.homelandSecurity.internal.util.database;

import net.democracycraft.homelandSecurity.internal.data.config.PluginSettings;
import net.democracycraft.homelandSecurity.internal.util.Delays;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The plugin's MySQL connection pool and its MyBatis mappers, built the way Realty's
 * {@code MariaDatabase} is. Every call runs off the main thread on the database executor.
 * <p>
 * Uses the MySQL driver the server already ships. A row record is filled by the names of its
 * components: each selected column, with its underscores dropped, names the component it fills,
 * so a query whose column has another name selects it {@code AS} the component's.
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

    private static final String DRIVER = "com.mysql.cj.jdbc.Driver";

    private final PooledDataSource dataSource;
    private final Configuration configuration;
    private final SqlSessionFactory sessionFactory;
    private final ScheduledThreadPoolExecutor executor;
    /** Every {@link #after} still waiting, so {@link #close} can fail them rather than strand them. */
    private final Set<CompletableFuture<Void>> waiting = ConcurrentHashMap.newKeySet();

    public HomelandDatabase(@NotNull PluginSettings.MysqlSettings mysql, @NotNull List<Class<?>> mappers) {
        this.dataSource = new PooledDataSource(DRIVER,
                jdbcUrl(mysql, mysql.database()) + "&rewriteBatchedStatements=true&createDatabaseIfNotExist=true",
                mysql.user(), mysql.password());
        this.dataSource.setPoolPingEnabled(true);
        this.dataSource.setPoolPingQuery("SELECT 1");
        this.dataSource.setPoolPingConnectionsNotUsedFor(30_000);

        Environment environment = new Environment("homeland-security", new JdbcTransactionFactory(), dataSource);
        this.configuration = new Configuration(environment);
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.setArgNameBasedConstructorAutoMapping(true);
        configuration.getTypeHandlerRegistry().register(UUID.class, UuidStringTypeHandler.class);
        mappers.forEach(configuration::addMapper);
        this.sessionFactory = new SqlSessionFactoryBuilder().build(configuration);

        this.executor = new ScheduledThreadPoolExecutor(4, Thread.ofPlatform()
                .name("HomelandSecurity-Database-", 0)
                .daemon(true)
                .factory());
        // A delay still running when the database closes is dropped with the executor.
        executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        // A delay ended early, as a lookup that answered inside its time limit ends its limit, leaves the queue.
        executor.setRemoveOnCancelPolicy(true);
    }

    /** The server's URL, or the schema's when {@code database} is given. */
    private static @NotNull String jdbcUrl(@NotNull PluginSettings.MysqlSettings mysql, @Nullable String database) {
        return "jdbc:mysql://" + mysql.host() + ":" + mysql.port() + "/" + (database == null ? "" : database)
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
        try (Connection connection = DriverManager.getConnection(jdbcUrl(mysql, null), mysql.user(), mysql.password());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE IF NOT EXISTS `" + mysql.database().replace("`", "``")
                    + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to create database '" + mysql.database()
                    + "'. Check credentials and privileges.", exception);
        }
    }

    /**
     * Runs {@code schema/tables.sql} off the main thread: every table, parents before children,
     * each {@code CREATE TABLE IF NOT EXISTS}. Runs after the migrations.
     */
    public @NotNull CompletableFuture<Void> createTables(@NotNull ComponentLogger logger) {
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
        return run(ExecutorType.SIMPLE, session -> write.accept(session.getMapper(mapper)));
    }

    /**
     * {@link #update} that answers with what the write returned, such as the rows a delete removed,
     * once it is committed.
     */
    public <M, T> @NotNull CompletableFuture<T> write(@NotNull Class<M> mapper, @NotNull Function<M, T> write) {
        return call(ExecutorType.SIMPLE, session -> write.apply(session.getMapper(mapper)));
    }

    /**
     * Writes many rows through a mapper as one JDBC batch in one transaction, off the main thread.
     * The rows go to the server together, not one round trip each. A batched statement returns no
     * row count, so a write that reads its own count belongs in {@link #update}.
     */
    public <M> @NotNull CompletableFuture<Void> batch(@NotNull Class<M> mapper, @NotNull Consumer<M> write) {
        return run(ExecutorType.BATCH, session -> write.accept(session.getMapper(mapper)));
    }

    /** Runs several mappers' writes in one transaction, off the main thread. */
    public @NotNull CompletableFuture<Void> transaction(@NotNull Consumer<SqlSession> work) {
        return run(ExecutorType.SIMPLE, work);
    }

    private @NotNull CompletableFuture<Void> run(@NotNull ExecutorType type, @NotNull Consumer<SqlSession> work) {
        return call(type, session -> {
            work.accept(session);
            return null;
        });
    }

    /** One transaction: committed when {@code work} returns, rolled back when it throws or the commit fails. */
    private <T> @NotNull CompletableFuture<T> call(@NotNull ExecutorType type, @NotNull Function<SqlSession, T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try (SqlSession session = sessionFactory.openSession(type, false)) {
                T result = work.apply(session);
                session.commit();
                return result;
            }
        }, executor);
    }

    /**
     * {@link #transaction} with the writes sent as JDBC batches, so many rows through one mapper go
     * to the server together. A read flushes the writes before it, so it sees them. A batched write
     * returns no row count.
     */
    public @NotNull CompletableFuture<Void> batchTransaction(@NotNull Consumer<SqlSession> work) {
        return run(ExecutorType.BATCH, work);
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
        executor.shutdown();
        CancellationException closed = new CancellationException("the database closed first");
        waiting.forEach(elapsed -> elapsed.completeExceptionally(closed));
        dataSource.forceCloseAll();
    }
}
