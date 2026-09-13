package net.democracycraft.homelandSecurity.api.gameplay.replay;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.UUID;

/**
 * One replay's components, indexed by what they are.
 * <p>
 * Scoped to a single replay, the way a {@code ClueManager} is scoped to a single investigation:
 * asking for "every actor" means every actor <em>on this stage</em>, never a global registry. A
 * component is indexed under every type it is assignable to, so
 * {@code getComponentsByType(NPCReplayActor.class)} answers with the player clones and the animals
 * alike, and a marker added tomorrow needs no change here to be findable.
 * <p>
 * The manager owns the tedious half of the stage: showing everything to a joining viewer, hiding
 * everything from a leaving one, destroying the lot at teardown - so a replay's own code is left
 * with the choreography that is actually its own, like when a corpse replaces a victim.
 */
public interface ReplayComponentManager {

    /** Registers a component, indexing it under every replay-component type it implements. */
    <ReplayComponentType extends ReplayComponent> void register(@NotNull ReplayComponentType component);

    /**
     * Unregisters a component. Does not destroy it - the caller decides whether the thing is being
     * retired or merely handed somewhere else.
     */
    void unregister(@NotNull ReplayComponent component);

    /** Every registered component assignable to the given type, in registration order. */
    <ReplayComponentType extends ReplayComponent> @NotNull Collection<ReplayComponentType>
            getComponentsByType(@NotNull Class<ReplayComponentType> componentTypeClass);

    /** A stage component by its own identity, or null when nothing here has it. */
    @Nullable ReplayStageComponent getStageComponent(@NotNull UUID componentUniqueIdentifier);

    @NotNull Collection<ReplayComponent> getComponents();

    /** Shows every stage component to a viewer - the join path. Script components are skipped. */
    void showAllTo(@NotNull Player viewer);

    /** Hides every stage component from a viewer - the leave path. */
    void hideAllFrom(@NotNull Player viewer);

    /** Destroys every stage component and forgets everything. The manager is done after this. */
    void destroyAll();
}
