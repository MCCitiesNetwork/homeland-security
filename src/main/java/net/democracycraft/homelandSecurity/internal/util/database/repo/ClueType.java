package net.democracycraft.homelandSecurity.internal.util.database.repo;

import java.util.Locale;

/**
 * Canonical clue type discriminator stored in {@code clue_type}.
 */
public enum ClueType {
    ITEM,
    PLAYER_CORPSE,
    TAMEABLE_CORPSE;


    public static ClueType fromDbValue(String value) {
        if (value == null) return null;
        try {
            return ClueType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
