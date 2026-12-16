package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class FugitiveStatusModule {
    private final @NotNull HomelandDatabase database;

    public FugitiveStatusModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public @NotNull CompletableFuture<Void> updateFugitiveStatus(@NotNull FugitiveStatusEntity status) {
        return database.update(FugitiveStatusMapper.class, mapper -> mapper.upsert(status));
    }

    public @NotNull CompletableFuture<FugitiveStatusEntity> getOrCreateFugitiveStatus(@NotNull UUID playerUniqueIdentifier) {
        return database.query(FugitiveStatusMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenApply(status -> status.orElseGet(() -> new FugitiveStatusEntity(playerUniqueIdentifier, 0L, false)));
    }
}
