package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public class PlayerKillsModule {

    private final @NotNull HomelandDatabase database;

    public PlayerKillsModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public @NotNull CompletableFuture<List<PlayerKillPairEntity>> loadAllPairs() {
        return database.query(PlayerKillPairMapper.class, PlayerKillPairMapper::selectAll);
    }

    public @NotNull CompletableFuture<List<PlayerKillTotalEntity>> loadAllTotals() {
        return database.query(PlayerKillTotalMapper.class, PlayerKillTotalMapper::selectAll);
    }

    public @NotNull CompletableFuture<Void> savePair(@NotNull PlayerKillPairEntity pair) {
        return database.update(PlayerKillPairMapper.class, mapper -> mapper.upsert(pair));
    }

    public @NotNull CompletableFuture<Void> saveTotal(@NotNull PlayerKillTotalEntity total) {
        return database.update(PlayerKillTotalMapper.class, mapper -> mapper.upsert(total));
    }

    public @NotNull CompletableFuture<Void> deletePair(@NotNull PlayerKillPairEntity pair) {
        return database.update(PlayerKillPairMapper.class, mapper -> mapper.delete(pair.pairUuid()));
    }

    public @NotNull CompletableFuture<Void> deleteTotal(@NotNull PlayerKillTotalEntity total) {
        return database.update(PlayerKillTotalMapper.class, mapper -> mapper.delete(total.killerUniqueIdentifier()));
    }

    /** Deletes and writes many pair rows as one batch. Nothing is sent when both are empty. */
    public @NotNull CompletableFuture<Void> writePairs(@NotNull Collection<PlayerKillPairEntity> deletes,
                                                       @NotNull Collection<PlayerKillPairEntity> saves) {
        if (deletes.isEmpty() && saves.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PlayerKillPairEntity> gone = List.copyOf(deletes);
        List<PlayerKillPairEntity> kept = List.copyOf(saves);
        return database.batch(PlayerKillPairMapper.class, mapper -> {
            gone.forEach(pair -> mapper.delete(pair.pairUuid()));
            kept.forEach(mapper::upsert);
        });
    }

    /** Deletes and writes many total rows as one batch. Nothing is sent when both are empty. */
    public @NotNull CompletableFuture<Void> writeTotals(@NotNull Collection<PlayerKillTotalEntity> deletes,
                                                        @NotNull Collection<PlayerKillTotalEntity> saves) {
        if (deletes.isEmpty() && saves.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PlayerKillTotalEntity> gone = List.copyOf(deletes);
        List<PlayerKillTotalEntity> kept = List.copyOf(saves);
        return database.batch(PlayerKillTotalMapper.class, mapper -> {
            gone.forEach(total -> mapper.delete(total.killerUniqueIdentifier()));
            kept.forEach(mapper::upsert);
        });
    }
}
