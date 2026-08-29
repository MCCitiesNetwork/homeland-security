package net.democracycraft.homelandSecurity.api.gameplay.investigation;

/**
 * Represents the status of an investigation.
 * <p>
 * Scene requirements by status:
 * <ul>
 *   <li>{@link #OPEN} - Claimed by a detective and being worked, scene required</li>
 *   <li>{@link #REPORTED} - Reported but not yet claimed, scene required (visitable while unclaimed)</li>
 *   <li>{@link #NOT_REPORTED} - Crime occurred but not reported, scene required</li>
 *   <li>{@link #SOLVED} - Case closed successfully, scene not required</li>
 *   <li>{@link #COLD} - Case archived/cold, scene not required</li>
 *   <li>{@link #SEARCHED} - Scene already searched, scene not required</li>
 * </ul>
 * <p>
 * Note: Admins with appropriate permissions can reactivate scenes for any
 * investigation regardless of status for review purposes.
 */
public enum InvestigationStatus {
    /**
     * Investigation has been claimed by a detective and is actively being worked on.
     * No further detectives may join it. Scene is required.
     */
    OPEN(true),

    /**
     * Investigation has been solved and closed.
     * Scene is not required (case completed).
     */
    SOLVED(false),

    /**
     * Crime has been reported but no detective has claimed it yet.
     * Scene is required: the case cannot be searched until a detective takes it, but the scene and
     * its corpse must stay in the world so responders can visit the report location.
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
    COLD(false),

    /**
     * Case has been already searched, no scene required
     */
    SEARCHED(false);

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

    /**
     * Checks if the case has been claimed by a detective and can therefore be worked on:
     * the crime scene may be searched and the investigation menus are visible to its detectives.
     * <p>
     * A {@link #REPORTED} case is deliberately not searchable: it is still waiting for a detective
     * to take it from the emergency reports menu.
     *
     * @return true if assigned detectives may work this case
     */
    public boolean isSearchable() {
        return this == OPEN;
    }

    /**
     * Checks if the case is still unclaimed, meaning a detective may assign themselves to it.
     *
     * @return true if a detective may still take this case
     */
    public boolean isClaimable() {
        return this == REPORTED;
    }

    /**
     * Checks if the case is finished, whether it was solved or given up on.
     * <p>
     * Nothing about a closed case earns progress any more: its detectives' sessions are deleted on
     * closure, so evidence still lying in an inventory must not be worth points a second time.
     *
     * @return true if the case is over
     */
    public boolean isClosed() {
        return this == SOLVED || this == COLD;
    }
}
