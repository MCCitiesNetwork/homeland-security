package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.internal.util.Identified;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** A part a player can have in a case. */
public enum CaseRole implements Identified {
    SUSPECT("suspect"),
    VICTIM("victim"),
    DETECTIVE("detective");

    private final @NotNull String id;

    CaseRole(@NotNull String id) {
        this.id = id;
    }

    /** The option's id in a dialog. */
    public @NotNull String id() {
        return id;
    }

    /** The role with this id, or empty for any other text, which a list reads as every role. */
    public static @NotNull Optional<CaseRole> fromId(@Nullable String id) {
        return Identified.byId(CaseRole.class, id);
    }
}
