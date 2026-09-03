package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillPairDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillPairDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillPairDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillTotalDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillTotalDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillTotalDaoRepository;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class PlayerKillsModule {

    private final @NotNull PlayerKillPairDaoRepository pairRepository;
    private final @NotNull PlayerKillTotalDaoRepository totalRepository;

    public PlayerKillsModule(
            @NotNull PlayerKillPairDaoRepository pairRepository,
            @NotNull PlayerKillTotalDaoRepository totalRepository
    ) {
        this.pairRepository = Objects.requireNonNull(pairRepository, "pairRepository");
        this.totalRepository = Objects.requireNonNull(totalRepository, "totalRepository");
    }

    public @NotNull CompletableFuture<? extends List<? extends PlayerKillPairDao>> loadAllPairs() {
        return pairRepository.loadAllAsync();
    }

    public @NotNull CompletableFuture<? extends List<? extends PlayerKillTotalDao>> loadAllTotals() {
        return totalRepository.loadAllAsync();
    }

    public @NotNull CompletableFuture<Void> savePair(@NotNull PlayerKillPairDao pair) {
        return pairRepository.saveAsync(pair).thenRun(() -> {});
    }

    public @NotNull CompletableFuture<Void> saveTotal(@NotNull PlayerKillTotalDao total) {
        return totalRepository.saveAsync(total).thenRun(() -> {});
    }

    public @NotNull CompletableFuture<Void> deletePair(@NotNull PlayerKillPairDao pair) {
        return pairRepository.deleteAsync(pair).thenRun(() -> {});
    }

    public @NotNull CompletableFuture<Void> deleteTotal(@NotNull PlayerKillTotalDao total) {
        return totalRepository.deleteAsync(total).thenRun(() -> {});
    }

    @Contract("_,_,_,_,_ -> new")
    public static @NotNull PlayerKillPairDao buildPairEntry(
            @NotNull UUID pairUuid,
            @NotNull UUID killerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            int killCount,
            long lastDecayAtEpochMs
    ) {
        return PlayerKillPairDaoImpl.builder()
                .pairUuid(pairUuid)
                .killerUniqueIdentifier(killerUniqueIdentifier)
                .victimUniqueIdentifier(victimUniqueIdentifier)
                .killCount(killCount)
                .lastDecayAtEpochMs(lastDecayAtEpochMs)
                .build();
    }

    @Contract("_,_,_ -> new")
    public static @NotNull PlayerKillTotalDao buildTotalEntry(
            @NotNull UUID killerUniqueIdentifier,
            int killCount,
            long lastDecayAtEpochMs
    ) {
        return PlayerKillTotalDaoImpl.builder()
                .killerUniqueIdentifier(killerUniqueIdentifier)
                .killCount(killCount)
                .lastDecayAtEpochMs(lastDecayAtEpochMs)
                .build();
    }
}
