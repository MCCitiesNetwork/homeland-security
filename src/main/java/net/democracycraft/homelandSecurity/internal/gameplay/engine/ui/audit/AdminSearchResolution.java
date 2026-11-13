package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * A second admin-search filter: how the case was resolved. Layers on top of the who-relation
 * filter, narrowing the same result set. Modular the same way - a new resolution angle is a new
 * constant plus its config label.
 */
public enum AdminSearchResolution implements Identified {

    /** No restriction on resolution: every case the who-filter matched. */
    DEFAULT {
        @Override
        public boolean matches(@NotNull Investigation<?, ?> investigation) {
            return true;
        }
    },
    /** Only cases the rules found to be self-defence. */
    SELF_DEFENCE {
        @Override
        public boolean matches(@NotNull Investigation<?, ?> investigation) {
            return investigation.isSelfDefence();
        }
    };

    /** Whether this resolution keeps the given case in the results. */
    public abstract boolean matches(@NotNull Investigation<?, ?> investigation);

    /** The next resolution in the rotation, for the search menu's single-option cycle. */
    public @NotNull AdminSearchResolution next() {
        AdminSearchResolution[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** The lower-case option id, as the single-option input and command literal spell it. */
    public @NotNull String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Parses an option id back to a constant, defaulting to {@link #DEFAULT}. */
    public static @NotNull AdminSearchResolution fromId(@Nullable String id) {
        return Identified.byIdIgnoringCase(AdminSearchResolution.class, id).orElse(DEFAULT);
    }
}
