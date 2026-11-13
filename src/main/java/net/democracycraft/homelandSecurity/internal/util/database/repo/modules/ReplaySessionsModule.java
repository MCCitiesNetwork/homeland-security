package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ReplaySessionMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ReplaySessionRow;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Persistence of replay viewer sessions - the restore guarantee, not the replay. Saved before
 * the viewer is moved, deleted only once they are restored.
 */
public class ReplaySessionsModule {

    private final @NotNull HomelandDatabase database;

    public ReplaySessionsModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /** Stores the session, replacing any this viewer already had. */
    public @NotNull CompletableFuture<Void> saveSession(@NotNull ReplaySessionRow session) {
        return database.update(ReplaySessionMapper.class, mapper -> mapper.upsert(session));
    }

    public @NotNull CompletableFuture<Optional<ReplaySessionRow>> findByViewer(@NotNull UUID viewerUniqueIdentifier) {
        return database.query(ReplaySessionMapper.class,
                mapper -> Optional.ofNullable(mapper.selectByViewer(viewerUniqueIdentifier)));
    }

    public @NotNull CompletableFuture<Void> deleteByViewer(@NotNull UUID viewerUniqueIdentifier) {
        return database.update(ReplaySessionMapper.class, mapper -> mapper.deleteByViewer(viewerUniqueIdentifier));
    }

    @Contract("_,_,_,_,_ -> new")
    public static @NotNull ReplaySessionRow buildSessionEntry(
            @NotNull UUID viewerUniqueIdentifier,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Location originalLocation,
            @NotNull GameMode originalGameMode,
            long startedAtEpochMs
    ) {
        return new ReplaySessionRow(
                viewerUniqueIdentifier,
                investigationUniqueIdentifier,
                originalLocation.getWorld().getUID(),
                originalLocation.getX(),
                originalLocation.getY(),
                originalLocation.getZ(),
                originalLocation.getYaw(),
                originalLocation.getPitch(),
                originalGameMode.name(),
                startedAtEpochMs);
    }
}
