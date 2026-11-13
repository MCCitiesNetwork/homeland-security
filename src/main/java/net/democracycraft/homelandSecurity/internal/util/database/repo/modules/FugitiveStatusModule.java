package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FugitiveStatusMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FugitiveStatusRow;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class FugitiveStatusModule {
    private final @NotNull HomelandDatabase database;

    public FugitiveStatusModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    public @NotNull CompletableFuture<Void> updateFugitiveStatus(@NotNull FugitiveStatusRow status) {
        return database.update(FugitiveStatusMapper.class, mapper -> mapper.upsert(status));
    }

    public @NotNull CompletableFuture<FugitiveStatusRow> getOrCreateFugitiveStatus(@NotNull UUID playerUniqueIdentifier) {
        return database.query(FugitiveStatusMapper.class, mapper -> mapper.select(playerUniqueIdentifier))
                .thenApply(status -> status != null ? status : new FugitiveStatusRow(playerUniqueIdentifier, 0L, false));
    }
}
