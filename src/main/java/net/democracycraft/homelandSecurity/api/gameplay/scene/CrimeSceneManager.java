package net.democracycraft.homelandSecurity.api.gameplay.scene;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Manager for crime scenes across all investigations.
 * <p>
 * Provides centralized management of crime scenes with O(1) lookup by investigation ID
 * and O(n) lookup by scene type. Ensures no duplicate scenes exist in memory.
 */
public interface CrimeSceneManager {

    /**
     * Gets all active crime scenes.
     *
     * @return unmodifiable collection of all active scenes
     */
    @NotNull Collection<CrimeScene<?>> getScenes();

    /**
     * Gets a crime scene by its investigation's unique identifier.
     *
     * @param investigationId the investigation UUID
     * @return Optional containing the crime scene if active
     */
    @NotNull Optional<CrimeScene<?>> getSceneByInvestigationId(@NotNull UUID investigationId);

    /**
     * Gets a crime scene for a specific investigation.
     *
     * @param investigation the investigation
     * @return Optional containing the crime scene if active
     */
    @NotNull Optional<CrimeScene<?>> getScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Gets all crime scenes of a specific type.
     *
     * @param sceneType the scene type class
     * @param <T>       the scene type
     * @return unmodifiable collection of scenes of that type
     */
    @NotNull <T extends CrimeScene<?>> Collection<T> getScenesByType(@NotNull Class<T> sceneType);

    /**
     * Activates a crime scene for an investigation.
     * If the scene already exists, returns the existing one.
     *
     * @param investigation the investigation to activate the scene for
     * @return the activated or existing crime scene
     */
    @NotNull CrimeScene<?> activateScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Deactivates and cleans up a crime scene for an investigation.
     *
     * @param investigation the investigation
     * @return true if a scene was deactivated, false if no scene was active
     */
    boolean deactivateScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Deactivates and cleans up a crime scene by investigation ID.
     *
     * @param investigationId the investigation UUID
     * @return true if a scene was deactivated, false if no scene was active
     */
    boolean deactivateScene(@NotNull UUID investigationId);

    /**
     * Checks if a crime scene is active for an investigation.
     *
     * @param investigation the investigation
     * @return true if a scene is active
     */
    boolean isSceneActive(@NotNull Investigation<?, ?> investigation);

    /**
     * Checks if a crime scene is active for an investigation by ID.
     *
     * @param investigationId the investigation UUID
     * @return true if a scene is active
     */
    boolean isSceneActive(@NotNull UUID investigationId);

    /**
     * Gets or creates a crime scene for an investigation.
     * Use this when you need the scene to exist.
     *
     * @param investigation the investigation
     * @return the existing or newly created crime scene
     */
    @NotNull CrimeScene<?> getOrActivateScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Gets all crime scenes that contain the specified location.
     *
     * @param location the location to check
     * @return collection of crime scenes that contain this location
     */
    @NotNull Collection<CrimeScene<?>> getScenesHere(@NotNull Location location);

    /**
     * Forces activation of a crime scene regardless of investigation status.
     * <p>
     * This should only be used by admins for review purposes on SOLVED or COLD cases.
     * Normal activation should use {@link #activateScene(Investigation)} which respects status.
     *
     * @param investigation the investigation to force activate the scene for
     * @return the activated or existing crime scene
     */
    @NotNull CrimeScene<?> forceActivateScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Checks if an investigation should have an active scene based on its status.
     * <p>
     * Returns true for: OPEN, REPORTED, NOT_REPORTED
     * Returns false for: SOLVED, COLD
     *
     * @param investigation the investigation to check
     * @return true if the investigation's status requires an active scene
     */
    boolean shouldHaveActiveScene(@NotNull Investigation<?, ?> investigation);

    /**
     * Ensures scene state matches investigation status.
     * <p>
     * Activates scene if status requires it and scene is not active.
     * Deactivates scene if status does not require it and scene is active.
     *
     * @param investigation the investigation to synchronize
     */
    void synchronizeSceneState(@NotNull Investigation<?, ?> investigation);

    /**
     * Cleans up all scenes, typically called on plugin disable.
     */
    void cleanupAll();
}
