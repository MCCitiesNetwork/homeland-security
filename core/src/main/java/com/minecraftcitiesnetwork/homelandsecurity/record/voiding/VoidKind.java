package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

/**
 * How much a void took off: a whole case, or one charge on one record.
 * <p>
 * Stored by name in {@code RecordVoid.voidKind}, so a constant is never renamed.
 */
public enum VoidKind {
    /** Everything a case put on anybody's record. The case also leaves gameplay. */
    CASE,
    /** One wanted entry on one record. Its case, if it has one, stays live. */
    CHARGE
}
