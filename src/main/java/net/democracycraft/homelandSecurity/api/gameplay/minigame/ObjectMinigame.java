package net.democracycraft.homelandSecurity.api.gameplay.minigame;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * A minigame that tracks and manages a collection of objects.
 *
 * @param <E> the type of entity being tracked
 */
public interface ObjectMinigame<E> extends Minigame {

    @NotNull Collection<E> getTrackedEntities();

    int getTrackedEntityCount();

    boolean isTracking(@NotNull E entity);

    boolean isTracking(@NotNull UUID entityId);

    void trackEntity(@NotNull E entity);

    void untrackEntity(@NotNull E entity);

    void onEntityInteract(@NotNull E entity);

    void onEntityComplete(@NotNull E entity);

    int getCompletedEntityCount();

    boolean areAllEntitiesComplete();
}
