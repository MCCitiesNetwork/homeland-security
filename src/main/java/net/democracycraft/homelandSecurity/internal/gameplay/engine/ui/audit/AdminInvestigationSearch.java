package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * The ways the admin search relates a player to investigations. Each is one query on
 * {@link net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager},
 * so a new angle is a new constant plus its manager method - no menu or command change.
 */
public enum AdminInvestigationSearch implements Identified {

    SUSPECT {
        @Override
        public @NotNull List<Investigation<?, ?>> find(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
            return List.copyOf(plugin.getInvestigationManager().getInvestigationsByPerpetratorUniqueIdentifier(playerId));
        }
    },
    VICTIM {
        @Override
        public @NotNull List<Investigation<?, ?>> find(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
            return List.copyOf(plugin.getInvestigationManager().getInvestigationsByVictimUniqueIdentifier(playerId));
        }
    },
    DETECTIVE {
        @Override
        public @NotNull List<Investigation<?, ?>> find(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
            return List.copyOf(plugin.getInvestigationManager().getInvestigationsByDetectiveUniqueIdentifier(playerId));
        }
    };

    /** The investigations this angle relates the player to. */
    public abstract @NotNull List<Investigation<?, ?>> find(@NotNull HomelandSecurity plugin, @NotNull UUID playerId);

    /** The next angle in the rotation, for the search menu's single-option cycle. */
    public @NotNull AdminInvestigationSearch next() {
        AdminInvestigationSearch[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** The lower-case option id, as the single-option input and command literal spell it. */
    public @NotNull String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Parses an option id back to a constant. */
    public static @NotNull Optional<AdminInvestigationSearch> fromId(@Nullable String id) {
        return Identified.byIdIgnoringCase(AdminInvestigationSearch.class, id);
    }
}
