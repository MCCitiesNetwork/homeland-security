package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

/**
 * Saves run one after another for each key, so two saves of one thing never pass each other. A save
 * is started only once the one before it of the same key has ended, whether that one worked or
 * failed. A key holds only its last save, and leaves the queue when that save ends; a save queued
 * behind it meanwhile keeps its place.
 *
 * @param <K> what a save is of, such as a case's id
 */
public final class SaveQueue<K> {

    private final @NotNull ConcurrentMap<K, CompletableFuture<?>> lastSaves = new ConcurrentHashMap<>();

    /**
     * Queues {@code save} behind the earlier saves of {@code key}. {@code save} is asked for only when
     * its turn comes, so what it writes is read then and not now.
     *
     * @return the save, which ends as {@code save}'s own future does; by then, when it was the last
     *         save of {@code key}, the key has left the queue
     */
    public <T> @NotNull CompletableFuture<T> queue(
            @NotNull K key, @NotNull Supplier<? extends CompletionStage<T>> save) {
        CompletableFuture<T> queued = new CompletableFuture<>();
        // Taking the key's place is the one atomic step, so saves keep the order they were queued in;
        // the chain is built after it, outside any lock, since a save may queue another of its own.
        CompletableFuture<?> previous = lastSaves.put(key, queued);
        CompletableFuture<?> turn = previous == null
                ? CompletableFuture.completedFuture(null)
                : previous.exceptionally(_ -> null); // a failed save does not hold up the next
        CompletableFuture<T> removed = queued.whenComplete((_, _) -> lastSaves.remove(key, queued));
        turn.thenCompose(_ -> save.get()).whenComplete((value, failure) -> {
            if (failure != null) {
                queued.completeExceptionally(failure);
            } else {
                queued.complete(value);
            }
        });
        return removed;
    }

    /**
     * Every save queued, of every key, done once each has ended, whether it worked or failed. A key's
     * last save ends after every earlier one of it, so waiting on the last of each is enough. A save
     * may queue another of its own while this waits, so the queue is looked at again when the saves
     * seen have ended, and this is done only when it holds none that is still running.
     */
    public @NotNull CompletableFuture<Void> all() {
        CompletableFuture<?>[] running = lastSaves.values().stream()
                .filter(save -> !save.isDone())
                .map(save -> save.exceptionally(_ -> null))
                .toArray(CompletableFuture<?>[]::new);
        if (running.length == 0) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.allOf(running).thenCompose(_ -> all());
    }

    /** Whether a save of {@code key} is still queued or running. */
    public boolean isQueued(@NotNull K key) {
        return lastSaves.containsKey(key);
    }
}
