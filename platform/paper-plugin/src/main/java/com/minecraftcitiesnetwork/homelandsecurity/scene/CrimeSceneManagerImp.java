package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.util.ClassHierarchy;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of {@link CrimeSceneManager}.
 * <p>
 * Manages all active crime scenes with O(1) lookup by investigation ID
 * and indexed access by scene type.
 */
public class CrimeSceneManagerImp implements CrimeSceneManager {

    private final @NotNull SceneHost plugin;

    /**
     * Primary index: Investigation UUID -> CrimeScene
     */
    private final @NotNull Map<UUID, CrimeScene<?>> byInvestigationId = new ConcurrentHashMap<>();

    /**
     * Type index: Scene class -> Set of scenes
     */
    private final @NotNull Map<Class<? extends CrimeScene<?>>, Set<CrimeScene<?>>> byType = new ConcurrentHashMap<>();

    public CrimeSceneManagerImp(@NotNull SceneHost plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Collection<CrimeScene<?>> scenes() {
        return Collections.unmodifiableCollection(byInvestigationId.values());
    }

    @Override
    public @NotNull Optional<CrimeScene<?>> getSceneByInvestigationId(@NotNull UUID investigationId) {
        Objects.requireNonNull(investigationId, "investigationId");
        return Optional.ofNullable(byInvestigationId.get(investigationId));
    }

    @Override
    public @NotNull Optional<CrimeScene<?>> getScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return getSceneByInvestigationId(investigation.uniqueIdentifier());
    }

    @Override
    @SuppressWarnings("unchecked")
    public @NotNull <T extends CrimeScene<?>> Collection<T> getScenesByType(@NotNull Class<T> sceneType) {
        Objects.requireNonNull(sceneType, "sceneType");
        Set<CrimeScene<?>> set = byType.get(sceneType);
        if (set == null || set.isEmpty()) {
            return Collections.emptyList();
        }

        return set.stream()
                .filter(sceneType::isInstance)
                .map(scene -> (T) scene)
                .toList();
    }

    @Override
    public @NotNull CrimeScene<?> activateScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        UUID investigationId = investigation.uniqueIdentifier();

        // Check if already active - return existing to avoid duplicates
        CrimeScene<?> existing = byInvestigationId.get(investigationId);
        if (existing != null) {
            // Heal the investigation's own reference: it can be cleared while the registry still
            // holds the scene, and the brushing pipeline resolves scenes through that reference -
            // a registered scene the investigation does not point at is unbrushable.
            setSceneOnInvestigation(investigation, existing);
            return existing;
        }

        // Create the appropriate scene type
        CrimeScene<?> scene = createScene(investigation);

        // Register in indexes
        registerScene(scene);

        // Set on the investigation for direct access
        setSceneOnInvestigation(investigation, scene);

        return scene;
    }

    @Override
    public boolean deactivateScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return deactivateSceneInternal(investigation.uniqueIdentifier());
    }

    @Override
    public boolean deactivateScene(@NotNull UUID investigationId) {
        Objects.requireNonNull(investigationId, "investigationId");
        return deactivateSceneInternal(investigationId);
    }

    private boolean deactivateSceneInternal(@NotNull UUID investigationId) {
        CrimeScene<?> scene = byInvestigationId.remove(investigationId);
        if (scene == null) {
            return false;
        }

        // Clean up the scene
        cleanupScene(scene);

        // Remove from type index
        removeFromTypeIndex(scene);

        // Clear from investigation
        scene.investigation().clearCrimeScene();

        return true;
    }

    @Override
    public boolean isSceneActive(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return isSceneActive(investigation.uniqueIdentifier());
    }

    @Override
    public boolean isSceneActive(@NotNull UUID investigationId) {
        Objects.requireNonNull(investigationId, "investigationId");
        return byInvestigationId.containsKey(investigationId);
    }

    @Override
    public @NotNull CrimeScene<?> getOrActivateScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");

        Optional<CrimeScene<?>> optionalCrimeScene = getScene(investigation);
        if (optionalCrimeScene.isPresent()) {
            return optionalCrimeScene.get();
        }

        return activateScene(investigation);
    }

    @Override
    public @NotNull Collection<CrimeScene<?>> getScenesHere(@NotNull Location location) {
        Objects.requireNonNull(location, "location");

        return scenes().stream()
                .filter(scene -> scene.centerLocation().getWorld().equals(location.getWorld()) // filter world
                        && scene.boundingBox().contains(location.toVector())) // filter bounding box contains location
                .toList();
    }

    @Override
    public @NotNull CrimeScene<?> forceActivateScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");

        // Check if already active - return existing to avoid duplicates
        Optional<CrimeScene<?>> existing = getScene(investigation);
        if (existing.isPresent()) {
            setSceneOnInvestigation(investigation, existing.get());
            return existing.get();
        }

        // Force create regardless of status (admin use)
        CrimeScene<?> scene = createScene(investigation);
        registerScene(scene);
        setSceneOnInvestigation(investigation, scene);

        return scene;
    }

    @Override
    public boolean shouldHaveActiveScene(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return investigation.status().requiresActiveScene();
    }

    @Override
    public void synchronizeSceneState(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");

        boolean shouldBeActive = shouldHaveActiveScene(investigation);
        boolean isActive = isSceneActive(investigation);

        if (shouldBeActive && !isActive) {
            // Status requires scene but none exists - activate
            activateScene(investigation);
        } else if (!shouldBeActive && isActive) {
            // Status doesn't require scene but one exists - deactivate
            deactivateScene(investigation);
        }
    }

    @Override
    public void cleanupAll() {
        // Clean up all active scenes through the same clear path as a normal deactivation
        // so corpse NPCs despawn on plugin disable
        for (UUID investigationId : new ArrayList<>(byInvestigationId.keySet())) {
            deactivateSceneInternal(investigationId);
        }

        byInvestigationId.clear();
        byType.clear();
    }


    /**
     * Sets the scene on the investigation object for direct access.
     */
    private void setSceneOnInvestigation(@NotNull Investigation<?, ?> investigation, @NotNull CrimeScene<?> scene) {
        if (investigation instanceof MurderInvestigation murder && scene instanceof MurderCrimeScene murderScene) {
            murder.setCrimeScene(murderScene);
        }
    }

    /**
     * Creates the appropriate scene type for an investigation.
     */
    private @NotNull CrimeScene<?> createScene(@NotNull Investigation<?, ?> investigation) {
        if (investigation instanceof MurderInvestigation murder) {
            return new MurderCrimeSceneImp(murder, plugin, plugin.murderCrimeSceneConfig());
        }

        throw new IllegalArgumentException("Unsupported investigation type: " + investigation.getClass().getName());
    }

    /**
     * Registers a scene in all indexes.
     */
    private void registerScene(@NotNull CrimeScene<?> scene) {
        UUID investigationId = scene.investigation().uniqueIdentifier();
        byInvestigationId.put(investigationId, scene);

        // Register in type index for all applicable types
        registerInTypeIndex(scene);
    }

    /**
     * Registers the scene under its class and every superclass and interface that is a crime scene.
     */
    private void registerInTypeIndex(@NotNull CrimeScene<?> scene) {
        for (Class<? extends CrimeScene<?>> type : ClassHierarchy.<CrimeScene<?>>within(CrimeScene.class, scene.getClass())) {
            byType.compute(type, (_, scenes) -> {
                Set<CrimeScene<?>> held = scenes == null ? ConcurrentHashMap.newKeySet() : scenes;
                held.add(scene);
                return held;
            });
        }
    }

    /**
     * Removes the scene from every type it was registered under, and drops a type nothing is left in.
     */
    private void removeFromTypeIndex(@NotNull CrimeScene<?> scene) {
        for (Class<? extends CrimeScene<?>> type : ClassHierarchy.<CrimeScene<?>>within(CrimeScene.class, scene.getClass())) {
            byType.computeIfPresent(type, (_, scenes) -> {
                scenes.remove(scene);
                return scenes.isEmpty() ? null : scenes;
            });
        }
    }

    /**
     * Cleans up a scene, hides borders, deactivates brushables, etc.
     */
    private void cleanupScene(@NotNull CrimeScene<?> scene) {
        // Hide from all players in scene
        for (Player player : scene.playersInScene()) {
            scene.hideBorders(player);
            scene.hideCluesDisplay(player);
        }

        // Anybody still walking here is walking to a scene that is about to stop existing - the
        // body despawns a few lines below. Every player in the world rather than only those inside
        // the box, because the ones being guided are by definition not there yet; the check is by
        // destination, so nobody guided elsewhere loses their arrow. Teardown is rare enough that
        // the sweep costs nothing.
        if (scene instanceof CrimeSceneImp<?, ?> sceneImp) {
            World sceneWorld = scene.centerLocation().getWorld();
            if (sceneWorld != null) {
                for (Player player : sceneWorld.getPlayers()) {
                    sceneImp.stopGuidanceInto(player);
                }
            }
        }

        // The scene is going away: dispose rather than deactivate, so displays of a case nobody
        // ever searched are removed too instead of being left standing in the world.
        if (scene instanceof MurderCrimeScene murderScene) {
            murderScene.disposeBrushables();
        }

        // The body goes with the scene. Teardown owns everything the crime put into the world, and
        // the corpse was the one part it did not: a solved case left its victim lying there, because
        // deactivation hid the borders and the clues around a body that stayed. Only the entity is
        // removed - the corpse clue is a database row, and a scene that activates again rebuilds it.
        if (scene.investigation() instanceof MurderInvestigation murderInvestigation) {
            try {
                murderInvestigation.corpse().destroy();
            } catch (Exception corpseAlreadyGone) {
                // A corpse that never spawned, or that an admin already deleted, must not stop the
                // rest of the teardown from running.
            }
        }
    }

}
