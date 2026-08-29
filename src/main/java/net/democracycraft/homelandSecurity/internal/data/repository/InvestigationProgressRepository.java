package net.democracycraft.homelandSecurity.internal.data.repository;

import net.democracycraft.homelandSecurity.api.service.dto.ClueDiscoveryType;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface InvestigationProgressRepository {

    @NotNull
    CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session);

    @NotNull
    CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigation(@NotNull UUID investigationId);

    @NotNull
    CompletableFuture<Void> saveClueDiscovery(@NotNull UUID sessionId, @NotNull UUID clueId, @NotNull ClueDiscoveryType discoveryType, long discoveredAtEpochMs);

    @NotNull
    CompletableFuture<Void> logAward(@NotNull UUID sessionId, int amount, String reason, long epochMs);

    CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId);
}

