package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The entry an audit was opened from, as its title names it.
 *
 * @param kind   a wanted entry or a jailing
 * @param values the entry's placeholders: {@code %points%} for a wanted entry, {@code %date%} for a jailing
 */
public record AuditSource(@NotNull Kind kind, @NotNull Map<String, String> values) {

    /** The kind of entry. Each has its own subject template in {@code audit-entry-menu.yml}. */
    public enum Kind {
        WANTED,
        JAIL
    }

    public AuditSource {
        values = Map.copyOf(values);
    }

    /** @param points the wanted points the entry added */
    public static @NotNull AuditSource wanted(int points) {
        return new AuditSource(Kind.WANTED, Map.of("%points%", String.valueOf(points)));
    }

    /** @param date when the player was jailed, formatted */
    public static @NotNull AuditSource jailed(@NotNull String date) {
        return new AuditSource(Kind.JAIL, Map.of("%date%", date));
    }
}
