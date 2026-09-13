package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of {@link CrimeSceneManager}.
 * <p>
 * Manages all active crime scenes with O(1) lookup by investigation ID
 * and indexed access by scene type.
 */
public class CrimeSceneManagerImp implements CrimeSceneManager {

    private final HomelandSecurity plugin;

    /**
     * Primary index: Investigation UUID -> CrimeScene
     */
    private final Map<UUID, CrimeScene<?>> byInvestigationId = new ConcurrentHashMap<>();

    /**
     * Type index: Scene class -> Set of scenes
     */
    private final Map<Class<? extends CrimeScene<?>>, Set<CrimeScene<?>>> byType = new ConcurrentHashMap<>();

    public CrimeSceneManagerImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Collection<CrimeScene<?>> getScenes() {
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
        return getSceneByInvestigationId(investigation.getUniqueIdentifier());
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
        UUID investigationId = investigation.getUniqueIdentifier();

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
        return deactivateSceneInternal(investigation.getUniqueIdentifier());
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
        scene.getInvestigation().clearCrimeScene();

        return true;
    }

    @Override
    public boolean isSceneActive(@NotNull Investigation<?, ?> investigation) {
        Objects.requireNonNull(investigation, "investigation");
        return isSceneActive(investigation.getUniqueIdentifier());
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

        return getScenes().stream()
                .filter(scene -> scene.getCenterLocation().getWorld().equals(location.getWorld()) // filter world
                        && scene.getBoundingBox().contains(location.toVector())) // filter bounding box contains location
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
        return investigation.getStatus().requiresActiveScene();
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
            return new MurderCrimeSceneImp(murder, plugin, plugin.getMurderCrimeSceneConfig());
        }

        throw new IllegalArgumentException("Unsupported investigation type: " + investigation.getClass().getName());
    }

    /**
     * Registers a scene in all indexes.
     */
    private void registerScene(@NotNull CrimeScene<?> scene) {
        UUID investigationId = scene.getInvestigation().getUniqueIdentifier();
        byInvestigationId.put(investigationId, scene);

        // Register in type index for all applicable types
        registerInTypeIndex(scene, scene.getClass());
    }

    /**
     * Recursively registers scene in type index for the class and all its supertypes.
     */
    @SuppressWarnings("unchecked")
    private void registerInTypeIndex(@NotNull CrimeScene<?> scene, @NotNull Class<?> clazz) {
        if (clazz == Object.class) {
            return;
        }

        if (CrimeScene.class.isAssignableFrom(clazz)) {
            byType.computeIfAbsent((Class<? extends CrimeScene<?>>) clazz, _ -> ConcurrentHashMap.newKeySet())
                    .add(scene);
        }

        // Register for superclass (may be null for interfaces)
        Class<?> superclass = clazz.getSuperclass();
        if (superclass != null) {
            registerInTypeIndex(scene, superclass);
        }

        // Register for interfaces
        for (Class<?> iface : clazz.getInterfaces()) {
            registerInTypeIndex(scene, iface);
        }
    }

    /**
     * Removes a scene from the type index.
     */
    @SuppressWarnings("unchecked")
    private void removeFromTypeIndex(@NotNull CrimeScene<?> scene) {
        Class<?> clazz = scene.getClass();

        while (clazz != null && clazz != Object.class) {
            if (CrimeScene.class.isAssignableFrom(clazz)) {
                Set<CrimeScene<?>> set = byType.get((Class<? extends CrimeScene<?>>) clazz);
                if (set != null) {
                    set.remove(scene);
                }
            }

            // Also remove from interfaces
            for (Class<?> iface : clazz.getInterfaces()) {
                if (CrimeScene.class.isAssignableFrom(iface)) {
                    Set<CrimeScene<?>> set = byType.get((Class<? extends CrimeScene<?>>) iface);
                    if (set != null) {
                        set.remove(scene);
                    }
                }
            }

            clazz = clazz.getSuperclass();
        }
    }

    /**
     * Cleans up a scene, hides borders, deactivates brushables, etc.
     */
    private void cleanupScene(@NotNull CrimeScene<?> scene) {
        // Hide from all players in scene
        for (Player player : scene.getPlayersInScene()) {
            scene.hideBorders(player);
            scene.hideCluesDisplay(player);
        }

        // Anybody still walking here is walking to a scene that is about to stop existing - the
        // body despawns a few lines below. Every player in the world rather than only those inside
        // the box, because the ones being guided are by definition not there yet; the check is by
        // destination, so nobody guided elsewhere loses their arrow. Teardown is rare enough that
        // the sweep costs nothing.
        if (scene instanceof CrimeSceneImp<?, ?> sceneImp) {
            World sceneWorld = scene.getCenterLocation().getWorld();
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
        if (scene.getInvestigation() instanceof MurderInvestigation murderInvestigation) {
            try {
                murderInvestigation.getCorpse().destroy();
            } catch (Exception corpseAlreadyGone) {
                // A corpse that never spawned, or that an admin already deleted, must not stop the
                // rest of the teardown from running.
            }
        }
    }

}
