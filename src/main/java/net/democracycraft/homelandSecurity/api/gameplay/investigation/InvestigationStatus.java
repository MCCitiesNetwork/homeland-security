package net.democracycraft.homelandSecurity.api.gameplay.investigation;

/**
 * Represents the status of an investigation.
 * <p>
 * Scene requirements by status:
 * <ul>
 *   <li>{@link #OPEN} - Active investigation, scene REQUIRED</li>
 *   <li>{@link #REPORTED} - Reported but not yet assigned, scene REQUIRED</li>
 *   <li>{@link #NOT_REPORTED} - Crime occurred but not reported, scene REQUIRED</li>
 *   <li>{@link #SOLVED} - Case closed successfully, scene NOT required</li>
 *   <li>{@link #COLD} - Case archived/cold, scene NOT required</li>
 * </ul>
 * <p>
 * Note: Admins with appropriate permissions can reactivate scenes for any
 * investigation regardless of status for review purposes.
 */
public enum InvestigationStatus {
    /**
     * Investigation is active and under investigation.
     * Scene is required.
     */
    OPEN(true),

    /**
     * Investigation has been solved and closed.
     * Scene is not required (case completed).
     */
    SOLVED(false),

    /**
     * Crime has been reported but not yet under active investigation.
     * Scene is required (awaiting detective assignment).
     */
    REPORTED(true),

    /**
     * Crime occurred but has not been reported.
     * Scene is required (crime scene is still active).
     */
    NOT_REPORTED(true),

    /**
     * Case has gone cold and been archived.
     * Scene is not required (no active investigation).
     */
    COLD(false);

    private final boolean requiresActiveScene;

    InvestigationStatus(boolean requiresActiveScene) {
        this.requiresActiveScene = requiresActiveScene;
    }

    /**
     * Checks if this status requires an active crime scene.
     * <p>
     * Statuses that require scenes are those where the investigation
     * is still potentially active or the crime scene is relevant.
     *
     * @return true if this status requires an active scene
     */
    public boolean requiresActiveScene() {
        return requiresActiveScene;
    }

    /**
     * Checks if a scene can be activated for this status.
     * <p>
     * All statuses allow scene activation (for admin review purposes),
     * but only some require it by default.
     *
     * @return true (scenes can always be activated by admins)
     */
    public boolean allowsSceneActivation() {
        return true; // Admins can always reactivate for review
    }
}
