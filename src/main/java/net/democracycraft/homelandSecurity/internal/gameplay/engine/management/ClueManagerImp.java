package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ClueManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Default {@link ClueManager} implementation.
 * <p>
 * This manager stores clues by type in a map keyed by {@code Class<? extends Clue>}.
 * When a clue is added, it is registered not only under its concrete class but also under:
 * <ul>
 *     <li>all superclasses up the hierarchy (until {@link Clue}), and</li>
 *     <li>all implemented interfaces that extend {@link Clue} (recursively).</li>
 * </ul>
 * This enables queries like "give me all clues that implement X" or "all clues of base type Y".
 * <p>
 * Concurrency notes:
 * <ul>
 *     <li>The top-level map is a {@link ConcurrentHashMap}.</li>
 *     <li>Each per-type list is a {@link Collections#synchronizedList(List)}.</li>
 *     <li>{@link #getCluesByType(Class)} returns the <em>live backing collection</em> for that type.
 *     External modifications to the returned collection will affect the manager.</li>
 * </ul>
 */
public class ClueManagerImp implements ClueManager {

    private final Map<Class<? extends Clue<?>>, List<Clue<?>>> cluesByType = new ConcurrentHashMap<>();
    private final Map<UUID, Clue<?>> byId = new ConcurrentHashMap<>();

    /**
     * Creates an empty clue manager.
     */
    public ClueManagerImp() {}

    /**
     * Retrieves all unique clues registered in the manager.
     * <p>
     * Because each clue is stored under multiple keys (class, superclasses, interfaces), this method
     * deduplicates the result by collecting into a {@link java.util.Set}.
     *
     * @return a snapshot containing all unique clues currently registered.
     */
    @Override
    public @NonNull Collection<Clue<?>> getClues() {
        return cluesByType.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toSet());
    }

    /**
     * Returns the live collection of clues registered under the given type.
     * <p>
     * If no collection exists for the given type yet, it is created.
     *
     * @param clueTypeClass the class or interface to filter by.
     * @param <ClueType>    the clue subtype.
     * @return a live, synchronized list containing the clues registered for {@code clueTypeClass}.
     */
    @Override
    @SuppressWarnings("unchecked")
    public <ClueType extends Clue<?>> @NonNull Collection<ClueType> getCluesByType(@NonNull Class<ClueType> clueTypeClass) {
        return (Collection<ClueType>) cluesByType.computeIfAbsent(
                clueTypeClass,
                clueClass -> Collections.synchronizedList(new ArrayList<>())
        );
    }

    /**
     * Adds a clue to the manager.
     * <p>
     * The clue will be registered under all related "clue types" of {@code clue.getClass()}, i.e.
     * its concrete class, its superclasses (up to {@link Clue}), and any interfaces in its hierarchy
     * that extend {@link Clue}.
     *
     * @param clue The clue instance to add. If {@code null}, the call is ignored.
     * @param <ClueType> The specific type of the clue.
     */
    @Override
    public <ClueType extends Clue<?>> void addClue(@NonNull ClueType clue) {
        if (clue == null) return;

        UUID id = Objects.requireNonNull(clue.getUniqueIdentifier(), "clue.getUniqueIdentifier()");
        byId.put(id, clue);

        Set<Class<? extends Clue<?>>> types = findAllClueTypes(clue.getClass());

        for (Class<? extends Clue<?>> type : types) {
            addClueToInternalMap(type, clue);
        }
    }

    /**
     * Adds a clue instance to the per-type backing list.
     */
    @SuppressWarnings("unchecked")
    private <ClueType extends Clue<?>> void addClueToInternalMap(Class<? extends Clue<?>> type, Clue<?> clue) {
        Class<ClueType> targetClass = (Class<ClueType>) type;
        ClueType targetClue = (ClueType) clue;

        getCluesByType(targetClass).add(targetClue);
    }

    /**
     * Removes a clue from all type registrations created during {@link #addClue(Clue)}.
     * <p>
     * If, after removal, a per-type list becomes empty it is removed from the internal map.
     *
     * @param clue The clue instance to remove. If {@code null}, the call is ignored.
     */
    @Override
    public void removeClue(@NonNull Clue<?> clue) {
        if (clue == null) return;

        UUID id = clue.getUniqueIdentifier();
        if (id != null) {
            byId.remove(id, clue);
        }

        Set<Class<? extends Clue<?>>> types = findAllClueTypes(clue.getClass());

        for (Class<? extends Clue<?>> type : types) {
            List<Clue<?>> list = cluesByType.get(type);
            if (list != null) {
                list.remove(clue);
                if (list.isEmpty()) {
                    cluesByType.remove(type);
                }
            }
        }
    }

    /**
     * Computes all classes and interfaces in the given type hierarchy that are assignable to
     * {@link Clue}.
     *
     * @param clazz the starting class to analyze.
     * @return a set of all related Clue classes/interfaces for hierarchy registration.
     */
    @SuppressWarnings("unchecked")
    private @NotNull Set<Class<? extends Clue<?>>> findAllClueTypes(Class<?> clazz) {
        Set<Class<? extends Clue<?>>> types = new HashSet<>();

        while (clazz != null && Clue.class.isAssignableFrom(clazz)) {
            types.add((Class<? extends Clue<?>>) clazz);

            for (Class<?> interfaces : clazz.getInterfaces()) {
                if (Clue.class.isAssignableFrom(interfaces)) {
                    types.add((Class<? extends Clue<?>>) interfaces);
                    types.addAll(findAllClueTypes(interfaces));
                }
            }
            clazz = clazz.getSuperclass();
        }
        return types;
    }

    @Override
    public @Nullable Clue<?> getClue(@NotNull UUID uniqueIdentifier) {
        Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        return byId.get(uniqueIdentifier);
    }

    @Override
    public boolean hasClue(@NotNull UUID uniqueIdentifier) {
        Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        return byId.containsKey(uniqueIdentifier);
    }
}