package net.democracycraft.homelandSecurity.internal.data.repository;

import net.democracycraft.homelandSecurity.api.service.dto.ClueDiscoveryType;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * No-op implementation used as a safe default until a DB-backed repository is provided.
 */
public class InvestigationProgressRepositoryNoop implements InvestigationProgressRepository {

    @Override
    public @NotNull CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    @Override
    public @NotNull CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId) {
        return CompletableFuture.completedFuture(false);
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigation(@NotNull UUID investigationId) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigations(@NotNull Collection<UUID> investigationIds) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public @NotNull CompletableFuture<Void> saveClueDiscovery(@NotNull UUID sessionId, @NotNull UUID clueId, @NotNull ClueDiscoveryType discoveryType, long discoveredAtEpochMs) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Void> logAward(
            @NotNull UUID sessionId,
            int amount,
            @NotNull String reason,
            long epochMs
    ) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId) {
        return CompletableFuture.completedFuture(null);
    }
}

