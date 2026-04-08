package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.investigation.InvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ClueManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface Investigation<VictimRoleType extends Victim, PerpetratorRoleType extends Perpetrator>
        extends DtoMutable<InvestigationDto> {

    void setStatus(InvestigationStatus status);

    void setTitle(Component title);

    @NotNull Component getTitle();

    @NotNull UUID getUniqueIdentifier();

    @NotNull VictimRoleType getVictim();

    @NotNull Collection<PerpetratorRoleType> getPerpetrators();

    @NotNull InvestigationStatus getStatus();

    @NotNull Location getCrimeLocation();

    /**
     * @return clue manager scoped to this investigation.
     */
    @NotNull ClueManager getClueManager();

    @NotNull Collection<Clue<?>> getClues();

    /**
     * Gets the crime scene for this investigation if it is currently active.
     * <p>
     * Crime scenes are managed by {@link net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager}.
     * Not all investigations have an active scene (e.g., archived cases loaded from DB).
     * Use {@link net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager#getOrActivateScene(Investigation)}
     * if you need to ensure the scene exists.
     *
     * @return Optional containing the crime scene if active, or empty if no scene is loaded
     */
    @NotNull Optional<? extends CrimeScene<?>> getCrimeScene();

    /**
     * Clears the crime scene for this investigation.
     * <p>
     * This is typically called by {@link net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager}
     * when deactivating scenes.
     */
    void clearCrimeScene();

    boolean isClue(Clue<?> clue);

    boolean isSelfDefence();

    // ==================== Detective Management ====================

    /**
     * Assigns a detective to this investigation.
     *
     * @param police the role object of the detective to assign
     */
    void assignDetective(@NotNull PoliceRole police);

    /**
     * Removes a detective from this investigation.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective to remove
     */
    void removeDetective(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Gets all detectives assigned to this investigation with their progress.
     *
     * @return collection of detective roles
     */
    @NotNull Collection<PoliceRole> getDetectives();

    /**
     * Gets a specific detective by their UUID.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective
     * @return the detective role, or null if not found
     */
    @Nullable PoliceRole getDetective(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Checks if a player is assigned as a detective to this investigation.
     *
     * @param police the role object of the detective to check
     * @return true if the player is a detective on this investigation
     */
    boolean isDetective(@NotNull PoliceRole police);

    /**
     * Checks if a player UUID is assigned as a detective to this investigation.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective to check
     * @return true if the player is a detective on this investigation
     */
    boolean isDetective(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Gets the progress of a specific detective on this investigation.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective
     * @return the progress value, or 0 if the detective is not found
     */
    int getDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier);

    /**
     * Sets the progress of a specific detective on this investigation.
     *
     * @param detectiveUniqueIdentifier the UUID of the detective
     * @param progress the new progress value
     */
    void setDetectiveProgress(@NotNull UUID detectiveUniqueIdentifier, int progress);

    // ==================== Placeholder Support ====================

    /**
     * Gets all available placeholders for this investigation.
     * <p>
     * Placeholders are used for UI display in menus and dialogs.
     * Subclasses should override this method to add type-specific placeholders.
     * <p>
     * Common placeholders:
     * <ul>
     *   <li>{@code %investigation_id%} - The unique identifier of the investigation</li>
     *   <li>{@code %investigation_title%} - The title of the investigation</li>
     *   <li>{@code %investigation_status%} - The current status (OPEN, CLOSED, COLD)</li>
     *   <li>{@code %clue_count%} - Number of clues in the investigation</li>
     *   <li>{@code %suspect_count%} - Number of suspects/perpetrators</li>
     *   <li>{@code %detective_count%} - Number of assigned detectives</li>
     *   <li>{@code %victim_id%} - The victim's unique identifier</li>
     *   <li>{@code %crime_world%} - The world where the crime occurred</li>
     *   <li>{@code %crime_x%}, {@code %crime_y%}, {@code %crime_z%} - Crime location coordinates</li>
     * </ul>
     *
     * @return a map of placeholder keys to their values
     */
    @NotNull Map<String, String> getPlaceholders();
}
