package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.ClueDiscoveryType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface InvestigationProgressRepository {

    @NotNull
    CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session);

    /**
     * Saves the session, and logs each of {@code awards} against it under {@code reason}, one row
     * each, only while its row is still stored: the check and the save are one write. A session
     * whose case's progress was deleted meanwhile is not written back. Every save of a session after
     * the one that first stores it goes this way.
     *
     * @return a future resolving to whether the row was there, so the session was saved
     */
    @NotNull
    CompletableFuture<Boolean> saveSessionIfStored(
            @NotNull InvestigationProgressSessionDto session, @NotNull List<Integer> awards, @NotNull String reason);

    @NotNull
    CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId);

    @NotNull
    CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigation(@NotNull UUID investigationId);

    /** The sessions of every one of these cases, read together rather than one case at a time. */
    @NotNull
    CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigations(@NotNull Collection<UUID> investigationIds);

    /**
     * {@link #listByInvestigations}, leaving out sessions whose status is exactly one of the ended
     * ones. A repository that cannot filter returns them all; the caller drops them either way.
     */
    @NotNull
    default CompletableFuture<Collection<InvestigationProgressSessionDto>> listActiveByInvestigations(
            @NotNull Collection<UUID> investigationIds) {
        return listByInvestigations(investigationIds);
    }

    @NotNull
    CompletableFuture<Void> saveClueDiscovery(@NotNull UUID sessionId, @NotNull UUID clueId, @NotNull ClueDiscoveryType discoveryType,
            long discoveredAtEpochMs);

    @NotNull
    CompletableFuture<Void> logAward(@NotNull UUID sessionId, int amount, @NotNull String reason, long epochMs);

    @NotNull CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId);
}

