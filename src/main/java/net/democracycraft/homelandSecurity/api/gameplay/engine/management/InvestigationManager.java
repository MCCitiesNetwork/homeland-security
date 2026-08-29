package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Manages the lifecycle and indexed access of {@link Investigation} instances.
 * <p>
 * Implementations should provide:
 * <ul>
 *     <li>O(1) average lookup by investigation unique identifier.</li>
 *     <li>Efficient lookups by victim/perpetrator unique identifiers.</li>
 *     <li>Type-based queries, ideally backed by a typed cache/index.</li>
 * </ul>
 */
public interface InvestigationManager {

    /**
     * @return a non-null snapshot view of all known investigations.
     */
    @NotNull Collection<Investigation<?, ?>> getInvestigations();

    /**
     * Returns investigations matching the provided type.
     * <p>
     * Implementations may cache results per {@code typeClass} (typed cache). Callers must treat the returned
     * collection as a snapshot (not a live view).
     *
     * @param typeClass investigation class to filter by.
     * @param <InvestigationType> investigation subtype.
     * @return non-null snapshot of matching investigations.
     */
    @NotNull <InvestigationType extends Investigation<?, ?>> Collection<InvestigationType> getInvestigationsByType(@NotNull Class<InvestigationType> typeClass);

    /**
     * Registers an investigation.
     * <p>
     * If an investigation with the same unique identifier already exists, the implementation may replace it.
     *
     * @param investigation investigation to add.
     */
    void addInvestigation(@NotNull Investigation<?, ?> investigation, boolean persist);


    /**
     * Unregisters an investigation.
     * <p>
     * If the investigation is not currently managed, this call should be a no-op.
     *
     * @param investigation investigation to remove.
     */
    void removeInvestigation(@NotNull Investigation<?, ?> investigation);

    /**
     * Looks up an investigation by its unique identifier.
     *
     * @param investigationUniqueIdentifier investigation id.
     * @return the investigation if present; otherwise {@code null}.
     */
    @Nullable Investigation<?, ?> getInvestigation(@NotNull UUID investigationUniqueIdentifier);

    /**
     * @param perpetratorUniqueIdentifier perpetrator id.
     * @return non-null snapshot of investigations involving the perpetrator.
     */
    @NotNull Collection<Investigation<?, ?>> getInvestigationsByPerpetratorUniqueIdentifier(@NotNull UUID perpetratorUniqueIdentifier);

    /**
     * @param victimUniqueIdentifier victim id.
     * @return non-null snapshot of investigations for the victim.
     */
    @NotNull Collection<Investigation<?, ?>> getInvestigationsByVictimUniqueIdentifier(@NotNull UUID victimUniqueIdentifier);

    boolean victimHasInvestigations(@NotNull UUID victimUniqueIdentifier);

    boolean perpetratorHasInvestigations(@NotNull UUID perpetratorUniqueIdentifier);

    @NotNull Collection<Investigation<?, ?>> getInvestigationsByClue(@NotNull Clue<?> clue);

    /**
     * Gets all investigations where the given player is assigned as a detective.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective
     * @return non-null snapshot of investigations where the player is a detective
     */
    @NotNull Collection<Investigation<?, ?>> getInvestigationsByDetectiveUniqueIdentifier(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Checks if a player is assigned as a detective to any investigation.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective
     * @return true if the player is a detective on at least one investigation
     */
    boolean detectiveHasInvestigations(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Persists the given investigation snapshot using the configured persistence service (if any).
     * <p>
     * This must never block the server thread.
     *
     * @param investigation investigation to persist.
     * @return a future that completes when persistence finishes (or immediately if persistence is not configured
     * or the investigation type is not supported).
     */
    @NotNull CompletableFuture<Void> saveInDatabase(@NotNull Investigation<?, ?> investigation);
}
