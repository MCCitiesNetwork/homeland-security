package net.democracycraft.homelandSecurity.internal.gameplay.replay;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponent;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayComponentManager;
import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayStageComponent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default {@link ReplayComponentManager}: one replay's components, indexed by kind, exactly the
 * shape the clue, NPC and replay registries already use.
 * <p>
 * A component is filed under every class and interface in its hierarchy that is assignable to
 * {@link ReplayComponent} - including {@code ReplayComponent} itself, which is what makes
 * {@link #getComponents()} nothing more than the broadest query rather than a second list to keep
 * in step. Each per-type list is appended to, so every answer comes back in registration order: the
 * cast is listed the way the timeline listed its tracks, and a screen reading them shows the same
 * order twice running.
 * <p>
 * Concurrency: a replay is <em>built</em> off the main thread - the timeline scripts asynchronously
 * and actors register as they are constructed - and then <em>rendered</em> on it, every tick. So
 * the indexes are concurrent structures, and every query answers with a copy taken under the list's
 * own lock. A render tick iterating a live list while a build appended to it is a
 * {@link java.util.ConcurrentModificationException} that would only ever appear under load.
 * <p>
 * Registering the same instance twice files it twice, deliberately unguarded: the alternative is a
 * membership scan on a path that takes thousands of keyframes, and a replay registers each of its
 * parts exactly once as it builds them.
 */
public class ReplayComponentManagerImp implements ReplayComponentManager {

    /** Every component under every type it is assignable to, in registration order per type. */
    private final Map<Class<? extends ReplayComponent>, List<ReplayComponent>> componentsByType =
            new ConcurrentHashMap<>();

    /**
     * Identity lookup, and only the stage side is in it: a script component has no identity of its
     * own - a keyframe is identified by where it sits in its track, not by a handle.
     */
    private final Map<UUID, ReplayStageComponent> stageComponentsByIdentifier = new ConcurrentHashMap<>();

    public ReplayComponentManagerImp() {
    }

    @Override
    public <ReplayComponentType extends ReplayComponent> void register(@NotNull ReplayComponentType component) {
        Objects.requireNonNull(component, "component");

        for (Class<? extends ReplayComponent> componentType : findAllComponentTypes(component.getClass())) {
            componentsByType.computeIfAbsent(componentType,
                    _ -> Collections.synchronizedList(new ArrayList<>())).add(component);
        }

        if (component instanceof ReplayStageComponent stageComponent) {
            stageComponentsByIdentifier.put(stageComponent.getUniqueIdentifier(), stageComponent);
        }
    }

    @Override
    public void unregister(@NotNull ReplayComponent component) {
        Objects.requireNonNull(component, "component");

        for (Class<? extends ReplayComponent> componentType : findAllComponentTypes(component.getClass())) {
            List<ReplayComponent> registered = componentsByType.get(componentType);
            if (registered == null) {
                continue;
            }
            synchronized (registered) {
                registered.remove(component);
                if (registered.isEmpty()) {
                    componentsByType.remove(componentType);
                }
            }
        }

        if (component instanceof ReplayStageComponent stageComponent) {
            // Two-argument remove: another component may already hold that identity, and this one
            // leaving must not take the sitting tenant's entry with it.
            stageComponentsByIdentifier.remove(stageComponent.getUniqueIdentifier(), stageComponent);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <ReplayComponentType extends ReplayComponent> @NotNull Collection<ReplayComponentType>
            getComponentsByType(@NotNull Class<ReplayComponentType> componentTypeClass) {
        Objects.requireNonNull(componentTypeClass, "componentTypeClass");
        List<ReplayComponent> registered = componentsByType.get(componentTypeClass);
        if (registered == null) {
            return List.of();
        }
        synchronized (registered) {
            // A copy, not the live list: the caller is usually a render tick, and the build that
            // fills these runs on another thread. Every element was filed under a type it is
            // assignable to, which is what makes the cast sound.
            return (Collection<ReplayComponentType>) List.copyOf(registered);
        }
    }

    @Override
    public @Nullable ReplayStageComponent getStageComponent(@NotNull UUID componentUniqueIdentifier) {
        Objects.requireNonNull(componentUniqueIdentifier, "componentUniqueIdentifier");
        return stageComponentsByIdentifier.get(componentUniqueIdentifier);
    }

    @Override
    public @NotNull Collection<ReplayComponent> getComponents() {
        // Everything is filed under ReplayComponent itself, so the whole set is the broadest query
        // and needs no separate list that could fall out of step with the indexes.
        return getComponentsByType(ReplayComponent.class);
    }

    @Override
    public void showAllTo(@NotNull Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        for (ReplayStageComponent stageComponent : getComponentsByType(ReplayStageComponent.class)) {
            stageComponent.showTo(viewer);
        }
    }

    @Override
    public void hideAllFrom(@NotNull Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        for (ReplayStageComponent stageComponent : getComponentsByType(ReplayStageComponent.class)) {
            stageComponent.hideFrom(viewer);
        }
    }

    @Override
    public void destroyAll() {
        // The stage query already answers with a copy, so the clear below cannot pull the list out
        // from under this loop.
        for (ReplayStageComponent stageComponent : getComponentsByType(ReplayStageComponent.class)) {
            stageComponent.destroy();
        }
        componentsByType.clear();
        stageComponentsByIdentifier.clear();
    }

    /**
     * Every class and interface in the hierarchy assignable to {@link ReplayComponent}, exactly as
     * the clue and replay registries walk theirs - {@code ReplayComponent} itself included, so the
     * broadest query answers with everything.
     */
    @SuppressWarnings("unchecked")
    private static @NotNull Set<Class<? extends ReplayComponent>> findAllComponentTypes(Class<?> startingClass) {
        Set<Class<? extends ReplayComponent>> componentTypes = new HashSet<>();

        Class<?> currentClass = startingClass;
        while (currentClass != null && ReplayComponent.class.isAssignableFrom(currentClass)) {
            componentTypes.add((Class<? extends ReplayComponent>) currentClass);

            for (Class<?> implementedInterface : currentClass.getInterfaces()) {
                if (ReplayComponent.class.isAssignableFrom(implementedInterface)) {
                    componentTypes.add((Class<? extends ReplayComponent>) implementedInterface);
                    componentTypes.addAll(findAllComponentTypes(implementedInterface));
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        return componentTypes;
    }
}
