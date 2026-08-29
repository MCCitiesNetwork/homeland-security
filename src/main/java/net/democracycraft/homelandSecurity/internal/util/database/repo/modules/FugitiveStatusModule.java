package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FugitiveStatusDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FugitiveStatusDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FugitiveStatusDaoRepository;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class FugitiveStatusModule {
    private final @NotNull HomelandSecurity plugin;

    private final @NotNull FugitiveStatusDaoRepository repository;

    public FugitiveStatusModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.repository = plugin.getDatabaseBootstrap().getFugitiveStatusDaoRepository();
    }

    public @NotNull CompletableFuture<Void> updateFugitiveStatus(@NotNull FugitiveStatusDao status) {
        return repository.saveAsync(status).thenRun(() -> {});
    }

    public @NotNull CompletableFuture<FugitiveStatusDao> getOrCreateFugitiveStatus(@NotNull UUID playerUniqueIdentifier) {
        return repository.findByColumnAsync("player_unique_identifier", playerUniqueIdentifier)
                .thenApply(list -> list.stream().findFirst().orElse(buildStatusEntry(playerUniqueIdentifier, 0L, false)));
    }

    @Contract("_,_,_ -> new")
    public static @NotNull FugitiveStatusDao buildStatusEntry(
            @NotNull UUID playerUniqueIdentifier,
            long timeAsFugitive,
            boolean isFugitive
    ){
        return FugitiveStatusDaoImpl.builder()
                .fugitive(isFugitive)
                .timeAsFugitive(timeAsFugitive)
                .playerUniqueIdentifier(playerUniqueIdentifier)
                .build();
    }


}
