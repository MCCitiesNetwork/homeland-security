package net.democracycraft.homelandSecurity.api.gameplay.investigation.progress;

/**
 * Defines the different sections of an investigation that can be unlocked through progress.
 * <p>
 * Each section has a progress threshold that must be met before a detective can view it.
 */
public enum InvestigationSection {

    /**
     * Basic information: title, status, creation date.
     * Usually unlocked immediately (0 progress required).
     */
    BASIC_INFO,

    /**
     * List of clues associated with the investigation.
     */
    CLUES,

    /**
     * List of suspects/perpetrators.
     */
    SUSPECTS,

    /**
     * Detailed victim information.
     */
    VICTIM_DETAILS,

    /**
     * Access to crime scene teleportation.
     */
    CRIME_SCENE,

    /**
     * Fight and attack details (specific to murder investigations).
     */
    FIGHT_DETAILS,

    /**
     * Ability to solve/close the case.
     */
    SOLVE_CASE
}
