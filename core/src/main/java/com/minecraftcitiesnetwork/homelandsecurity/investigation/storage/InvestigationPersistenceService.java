package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationDto;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * High-level persistence service used by the InvestigationManager.
 */
public interface InvestigationPersistenceService<InvestigationDtoType extends InvestigationDto> {

    /** Loads all persisted investigations into memory. */
    @NotNull CompletableFuture<Void> loadAllAsync();

    /** Persists a single investigation snapshot (currently murder investigations only). */
    @NotNull CompletableFuture<Void> saveAsync(@NotNull InvestigationDtoType dto);
}

