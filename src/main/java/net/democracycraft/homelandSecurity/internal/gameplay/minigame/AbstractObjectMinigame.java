package net.democracycraft.homelandSecurity.internal.gameplay.minigame;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.ObjectMinigame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Abstract implementation of EntityMinigame that tracks entities.
 *
 * @param <E> the type of entity being tracked
 */
public abstract class AbstractObjectMinigame<E> extends AbstractMinigame implements ObjectMinigame<E> {

    protected final Map<UUID, E> trackedEntities = new ConcurrentHashMap<>();
    protected final Set<UUID> completedEntities = ConcurrentHashMap.newKeySet();

    protected AbstractObjectMinigame(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            int durationSeconds
    ) {
        super(plugin, player, durationSeconds);
    }

    protected abstract @NotNull UUID getEntityId(@NotNull E entity);

    @Override
    public @NotNull Collection<E> getTrackedEntities() {
        return Collections.unmodifiableCollection(trackedEntities.values());
    }

    @Override
    public int getTrackedEntityCount() {
        return trackedEntities.size();
    }

    @Override
    public boolean isTracking(@NotNull E entity) {
        return trackedEntities.containsKey(getEntityId(entity));
    }

    @Override
    public boolean isTracking(@NotNull UUID entityId) {
        return trackedEntities.containsKey(entityId);
    }

    @Override
    public void trackEntity(@NotNull E entity) {
        trackedEntities.put(getEntityId(entity), entity);
    }

    @Override
    public void untrackEntity(@NotNull E entity) {
        trackedEntities.remove(getEntityId(entity));
    }

    @Override
    public void onEntityInteract(@NotNull E entity) {}

    @Override
    public void onEntityComplete(@NotNull E entity) {
        completedEntities.add(getEntityId(entity));
        if (areAllEntitiesComplete()) {
            onComplete();
        }
    }

    @Override
    public int getCompletedEntityCount() {
        return completedEntities.size();
    }

    @Override
    public boolean areAllEntitiesComplete() {
        return completedEntities.size() >= trackedEntities.size() && !trackedEntities.isEmpty();
    }

    public boolean isEntityCompleted(@NotNull E entity) {
        return completedEntities.contains(getEntityId(entity));
    }

    public int getRemainingEntityCount() {
        return trackedEntities.size() - completedEntities.size();
    }

    @Override
    protected @NotNull Map<String, String> getActionBarPlaceholders() {
        Map<String, String> placeholders = super.getActionBarPlaceholders();
        placeholders.put("%total_entities%", String.valueOf(getTrackedEntityCount()));
        placeholders.put("%completed_entities%", String.valueOf(getCompletedEntityCount()));
        placeholders.put("%remaining_entities%", String.valueOf(getRemainingEntityCount()));
        return placeholders;
    }
}
