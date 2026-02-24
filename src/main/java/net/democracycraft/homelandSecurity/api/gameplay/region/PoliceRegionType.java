package net.democracycraft.homelandSecurity.api.gameplay.region;

/**
 * Types of police regions that can be identified via WorldGuard flags.
 */
public enum PoliceRegionType {
    /**
     * Police processing room where suspects are processed.
     */
    PROCESSING_ROOM,

    /**
     * Solitary confinement cells for isolated detention.
     */
    SOLITARY_CONFINEMENT,

    /**
     * General jail/holding area.
     */
    JAIL
}
