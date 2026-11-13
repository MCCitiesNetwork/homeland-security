package net.democracycraft.homelandSecurity.internal.util;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

/**
 * A wait that ends with the plugin: {@code HomelandDatabase}, in production. A time limit on a
 * lookup waits here rather than on {@code orTimeout} or {@code completeOnTimeout}, whose timer is the
 * JVM's own and is never shut down, so a limit still running at a stop would fire after the plugin had
 * gone, and run what was chained on it on that timer's one thread.
 */
@FunctionalInterface
public interface Delays {

    /** Completes once {@code delay} has passed, and fails if the plugin stops first. */
    @NotNull CompletableFuture<Void> after(@NotNull Duration delay);

    /**
     * {@code future}, or a {@link TimeoutException} once {@code limit} has passed without it. A future
     * of its own: running out of time ends this wait and not {@code future}, which a later ask can
     * still join. When {@code future} answers first its timer is ended with it. A wait cut short by a
     * stop fails with the stop's own failure, a {@code CancellationException}, not as a timeout.
     */
    default <T> @NotNull CompletableFuture<T> within(@NotNull CompletableFuture<T> future, @NotNull Duration limit) {
        CompletableFuture<T> bounded = new CompletableFuture<>();
        future.whenComplete((value, failure) -> {
            if (failure != null) {
                bounded.completeExceptionally(failure);
            } else {
                bounded.complete(value);
            }
        });
        if (bounded.isDone()) {
            return bounded;
        }
        CompletableFuture<Void> timer = after(limit);
        timer.whenComplete((_, stopped) -> bounded.completeExceptionally(stopped != null
                ? stopped
                : new TimeoutException("no answer within " + limit.toMillis() + " ms")));
        bounded.whenComplete((_, _) -> timer.complete(null));
        return bounded;
    }
}
