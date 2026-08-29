package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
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

