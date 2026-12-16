package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding.SceneReachability;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.ObjectMinigame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Abstract implementation of EntityMinigame that tracks entities.
 *
 * @param <E> the type of entity being tracked
 */
public abstract class AbstractObjectMinigame<E> extends AbstractMinigame implements ObjectMinigame<E> {

    protected final @NotNull Map<UUID, E> trackedEntities = new ConcurrentHashMap<>();
    protected final @NotNull Set<UUID> completedEntities = ConcurrentHashMap.newKeySet();

    protected AbstractObjectMinigame(
            @NotNull Plugin plugin, @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper,
            @NotNull Supplier<PerformanceModeManager> performanceModeManager, @NotNull Supplier<SceneReachability> sceneReachability,
            @NotNull Supplier<HomelandDatabase> homelandDatabase, @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Supplier<PacketBrushableManager> packetBrushableManager, @NotNull Supplier<DetectiveStepManager> detectiveStepManager,
            @NotNull Supplier<InvestigationLifecycleService> investigationLifecycleService, @NotNull Supplier<MinigameManager> minigameManager,
            @NotNull Player player,
            int durationSeconds
    ) {
        super(plugin, investigationAccessHelper, performanceModeManager, sceneReachability, homelandDatabase, investigationManager, packetBrushableManager,
                detectiveStepManager, investigationLifecycleService, minigameManager, player, durationSeconds);
    }

    protected abstract @NotNull UUID getEntityId(@NotNull E entity);

    @Override
    public @NotNull Collection<E> trackedEntities() {
        return Collections.unmodifiableCollection(trackedEntities.values());
    }

    @Override
    public int trackedEntityCount() {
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
        markEntityCompleted(entity);
        if (areAllEntitiesComplete()) {
            onComplete();
        }
    }

    /**
     * Counts an entity as complete without ending the game, for a subclass that has more to say
     * about the entity before the game ends.
     */
    protected void markEntityCompleted(@NotNull E entity) {
        completedEntities.add(getEntityId(entity));
    }

    @Override
    public int completedEntityCount() {
        return completedEntities.size();
    }

    @Override
    public boolean areAllEntitiesComplete() {
        return completedEntities.size() >= trackedEntities.size() && !trackedEntities.isEmpty();
    }

    public boolean isEntityCompleted(@NotNull E entity) {
        return completedEntities.contains(getEntityId(entity));
    }

    public int remainingEntityCount() {
        return trackedEntities.size() - completedEntities.size();
    }

    @Override
    protected @NotNull Map<String, String> actionBarPlaceholders() {
        Map<String, String> placeholders = super.actionBarPlaceholders();
        placeholders.put("%total_entities%", String.valueOf(trackedEntityCount()));
        placeholders.put("%completed_entities%", String.valueOf(completedEntityCount()));
        placeholders.put("%remaining_entities%", String.valueOf(remainingEntityCount()));
        return placeholders;
    }
}
