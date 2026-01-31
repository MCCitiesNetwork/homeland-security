package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

/**
 * Central registry for {@link Clue} instances discovered/created during gameplay.
 * <p>
 * Implementations are expected to support:
 * <ul>
 *     <li>Retrieving all currently registered clues.</li>
 *     <li>Querying clues by a concrete {@link Clue} class, a parent class, or an interface.</li>
 *     <li>Adding and removing clues at runtime.</li>
 * </ul>
 */
public interface ClueManager {

    /**
     * Returns all clues currently registered in the manager.
     * <p>
     *
     * @return all registered clues.
     */
    @NotNull Collection<Clue<?>> getClues();

    /**
     * Returns all clues registered under the provided clue type.
     * <p>
     * The type may be a concrete {@link Clue} class, a superclass, or an interface implemented by
     * the clues.
     *
     * @param typeClass the type used to filter clues.
     * @param <ClueType> the clue subtype.
     * @return the clues that match (or were registered under) the provided type.
     */
    <ClueType extends Clue<?>> @NotNull Collection<ClueType> getCluesByType(@NotNull Class<ClueType> typeClass);

    /**
     * Registers a clue in the manager.
     *
     * @param clue the clue instance to register.
     * @param <ClueType> the specific clue subtype.
     */
    <ClueType extends Clue<?>> void addClue(@NotNull ClueType clue);

    /**
     * Unregisters a clue from the manager.
     *
     * @param clue the clue instance to unregister.
     */
    void removeClue(@NotNull Clue<?> clue);

    /**
     * Retrieves a clue by its unique identifier.
     *
     * @param uniqueIdentifier the clue unique identifier.
     * @return the clue if present; otherwise {@code null}.
     */
    @Nullable Clue<?> getClue(@NotNull UUID uniqueIdentifier);

    /**
     * Checks whether a clue with the given unique identifier is registered.
     *
     * @param uniqueIdentifier the clue unique identifier.
     * @return true if present.
     */
    boolean hasClue(@NotNull UUID uniqueIdentifier);

}
