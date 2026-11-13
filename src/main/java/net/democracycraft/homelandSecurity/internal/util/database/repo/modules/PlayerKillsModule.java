package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillPairMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillPairRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillTotalMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillTotalRow;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class PlayerKillsModule {

    private final @NotNull HomelandDatabase database;

    public PlayerKillsModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public @NotNull CompletableFuture<List<PlayerKillPairRow>> loadAllPairs() {
        return database.query(PlayerKillPairMapper.class, PlayerKillPairMapper::selectAll);
    }

    public @NotNull CompletableFuture<List<PlayerKillTotalRow>> loadAllTotals() {
        return database.query(PlayerKillTotalMapper.class, PlayerKillTotalMapper::selectAll);
    }

    public @NotNull CompletableFuture<Void> savePair(@NotNull PlayerKillPairRow pair) {
        return database.update(PlayerKillPairMapper.class, mapper -> mapper.upsert(pair));
    }

    public @NotNull CompletableFuture<Void> saveTotal(@NotNull PlayerKillTotalRow total) {
        return database.update(PlayerKillTotalMapper.class, mapper -> mapper.upsert(total));
    }

    public @NotNull CompletableFuture<Void> deletePair(@NotNull PlayerKillPairRow pair) {
        return database.update(PlayerKillPairMapper.class, mapper -> mapper.delete(pair.pairUuid()));
    }

    public @NotNull CompletableFuture<Void> deleteTotal(@NotNull PlayerKillTotalRow total) {
        return database.update(PlayerKillTotalMapper.class, mapper -> mapper.delete(total.killerUniqueIdentifier()));
    }

    /** Deletes and writes many pair rows as one batch. Nothing is sent when both are empty. */
    public @NotNull CompletableFuture<Void> writePairs(@NotNull Collection<PlayerKillPairRow> deletes,
                                                       @NotNull Collection<PlayerKillPairRow> saves) {
        if (deletes.isEmpty() && saves.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PlayerKillPairRow> gone = List.copyOf(deletes);
        List<PlayerKillPairRow> kept = List.copyOf(saves);
        return database.batch(PlayerKillPairMapper.class, mapper -> {
            gone.forEach(pair -> mapper.delete(pair.pairUuid()));
            kept.forEach(mapper::upsert);
        });
    }

    /** Deletes and writes many total rows as one batch. Nothing is sent when both are empty. */
    public @NotNull CompletableFuture<Void> writeTotals(@NotNull Collection<PlayerKillTotalRow> deletes,
                                                        @NotNull Collection<PlayerKillTotalRow> saves) {
        if (deletes.isEmpty() && saves.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PlayerKillTotalRow> gone = List.copyOf(deletes);
        List<PlayerKillTotalRow> kept = List.copyOf(saves);
        return database.batch(PlayerKillTotalMapper.class, mapper -> {
            gone.forEach(total -> mapper.delete(total.killerUniqueIdentifier()));
            kept.forEach(mapper::upsert);
        });
    }
}
