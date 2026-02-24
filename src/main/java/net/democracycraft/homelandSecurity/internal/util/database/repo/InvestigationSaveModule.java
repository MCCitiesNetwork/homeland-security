package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A modular unit responsible for persisting and loading a specific part of a murder investigation.
 * <p>
 * Each module handles saving and loading a normalized subset of the investigation data (e.g., base investigation,
 * murder-specific fields, fights, attacks, clues, corpse clues).
 * <p>
 * Modules are executed sequentially to maintain referential integrity (parent tables first when saving,
 * child tables can be loaded in parallel after parent data is available).
 */
public interface InvestigationSaveModule {

    /**
     * Saves the relevant portion of the investigation DTO to the database asynchronously.
     *
     * @param dto                the murder investigation DTO to persist
     * @param databaseBootstrap  provides access to generated DAO repositories
     * @return a CompletableFuture that completes when the save operation finishes
     */
    @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto,
                                                @NotNull DatabaseBootstrap databaseBootstrap);

    /**
     * Loads data from the database and populates the investigation builder map.
     * <p>
     * Each module loads its relevant data and adds it to the builders map, keyed by investigation UUID.
     * The builders accumulate data from all modules until a complete DTO can be constructed.
     *
     * @param builders           map of investigation UUID to builder accumulating loaded data
     * @param databaseBootstrap  provides access to generated DAO repositories
     * @return a CompletableFuture that completes when the load operation finishes
     */
    @NotNull CompletableFuture<Void> loadAsync(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
                                                @NotNull DatabaseBootstrap databaseBootstrap);

    /**
     * Descriptive name of this module for logging purposes.
     */
    @NotNull String getModuleName();
}

