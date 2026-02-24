package net.democracycraft.homelandSecurity.api.gameplay.region;

/**
 * Expected values for WorldGuard flags when matching police regions.
 */
public enum FlagExpectedValue {
    /**
     * Flag must be set to ALLOW (StateFlag.State.ALLOW).
     */
    ALLOW,

    /**
     * Flag must be set to DENY (StateFlag.State.DENY).
     */
    DENY,

    /**
     * Flag must be set to true (Boolean.TRUE).
     */
    TRUE,

    /**
     * Flag must be set to false (Boolean.FALSE).
     */
    FALSE,

    /**
     * Flag just needs to be present with any non-null value.
     */
    ANY
}
