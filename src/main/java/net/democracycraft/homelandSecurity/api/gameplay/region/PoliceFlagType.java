package net.democracycraft.homelandSecurity.api.gameplay.region;

/**
 * Types of police flags that can be identified via WorldGuard
 */
public enum PoliceFlagType {
    /**
     * Police processing room where suspects are processed.
     */
    PROCESSING_ROOM,


    /**
     * Flag to get the main Jail for a processing room
     */
    PROCESSING_ROOM_JAIL,

    /**
     * Solitary confinement cells for isolated detention.
     */
    SOLITARY_CONFINEMENT,

    /**
     * Flag to get the main Jail for a solitary confinement cell
     */
    SOLITARY_CONFINEMENT_JAIL,

    /**
     * General jail/holding area.
     */
    JAIL,

    JAIL_MINE,

}
