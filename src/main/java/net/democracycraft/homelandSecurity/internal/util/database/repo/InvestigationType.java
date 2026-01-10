package net.democracycraft.homelandSecurity.internal.util.database.repo;

import java.util.Locale;

/**
 * Canonical investigation type discriminator stored in {@code investigations.investigation_type}
 */
public enum InvestigationType {
    MURDER;

    public static InvestigationType fromDbValue(String value) {
        if (value == null) return null;
        try {
            return InvestigationType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
