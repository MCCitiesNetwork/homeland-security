package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import org.apache.ibatis.session.SqlSession;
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
 * Saves run one module after another, parent tables first. A load is split in two: the module's
 * query, which may run beside the other modules' queries, and {@link Loaded#applyTo}, which hands
 * the rows to the builders and runs on one thread, in module order.
 */
public interface InvestigationSaveModule {

    /**
     * Writes this module's part of the case, where it is new or has changed since it was stored,
     * inside the one transaction a save of the case runs in. Off the main thread.
     *
     * @param session the save's session; the caller commits it
     * @param dto     the case as it is now
     * @param stored  what is known to be stored, which this marks with what it writes. It is a copy,
     *                kept only once the transaction commits
     */
    void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored);

    /**
     * Reads this module's rows for the cases in scope, off the main thread, in one query per table.
     * Nothing touches a builder until the returned rows are applied, and the rows are handled the
     * same whatever the scope, so one case builds exactly as the boot builds it.
     *
     * @param scope the cases to read: {@link CaseScope#live()} at boot, {@link CaseScope#one} for review
     * @return the rows read, ready to be applied to the builders
     */
    @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope);

    /**
     * Descriptive name of this module for logging purposes.
     */
    @NotNull String getModuleName();

    /** Rows a module has read, waiting to be handed to the builders. */
    @FunctionalInterface
    interface Loaded {

        /**
         * Hands the rows to the builders, keyed by investigation UUID. The base module makes the
         * builders; every other module fills in the ones it finds.
         */
        void applyTo(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders);
    }
}
