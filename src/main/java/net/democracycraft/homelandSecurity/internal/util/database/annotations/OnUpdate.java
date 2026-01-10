package net.democracycraft.homelandSecurity.internal.util.database.annotations;

/**
 * Foreign key ON UPDATE action.
 */
public enum OnUpdate {
    RESTRICT,
    CASCADE,
    SET_NULL,
    NO_ACTION
}

