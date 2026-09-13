package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ReplaySessionDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ReplaySessionDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.ReplaySessionDaoRepository;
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

    private final @NotNull ReplaySessionDaoRepository repository;

    public ReplaySessionsModule(@NotNull ReplaySessionDaoRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public @NotNull CompletableFuture<Void> saveSession(@NotNull ReplaySessionDao session) {
        return repository.saveAsync(session).thenRun(() -> {});
    }

    public @NotNull CompletableFuture<Optional<ReplaySessionDao>> findByViewer(@NotNull UUID viewerUniqueIdentifier) {
        return repository.findByColumnAsync("viewer_unique_identifier", viewerUniqueIdentifier)
                .thenApply(rows -> rows.stream().findFirst());
    }

    public @NotNull CompletableFuture<Void> deleteByViewer(@NotNull UUID viewerUniqueIdentifier) {
        return repository.loadAsync(viewerUniqueIdentifier)
                .thenCompose(row -> row
                        .map(session -> repository.deleteAsync(session).thenRun(() -> {}))
                        .orElseGet(() -> CompletableFuture.completedFuture(null)));
    }

    @Contract("_,_,_,_,_ -> new")
    public static @NotNull ReplaySessionDao buildSessionEntry(
            @NotNull UUID viewerUniqueIdentifier,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Location originalLocation,
            @NotNull GameMode originalGameMode,
            long startedAtEpochMs
    ) {
        return ReplaySessionDaoImpl.builder()
                .viewerUniqueIdentifier(viewerUniqueIdentifier)
                .investigationUniqueIdentifier(investigationUniqueIdentifier)
                .worldUniqueIdentifier(originalLocation.getWorld().getUID())
                .x(originalLocation.getX())
                .y(originalLocation.getY())
                .z(originalLocation.getZ())
                .yaw(originalLocation.getYaw())
                .pitch(originalLocation.getPitch())
                .originalGamemode(originalGameMode.name())
                .startedAtEpochMs(startedAtEpochMs)
                .build();
    }
}
