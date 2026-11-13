package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

/**
 * What a row on the case board opens, for one viewer.
 */
public final class CaseBoardRows {

    /** What clicking a row does. */
    public enum Opening {
        /** Nothing. The row is not shown as a button. */
        NONE,
        /** Asks the viewer whether to claim the case. */
        CLAIM,
        /** Opens the case with nothing on it that changes the case. */
        READ_ONLY,
        /** Opens the case as its own screen, with every action the viewer may use. */
        CHANGE
    }

    /**
     * The permissions that decide what a row opens.
     *
     * @param detective whether the viewer holds {@code homelandsecurity.detective}
     * @param activeAll whether the viewer holds {@code homelandsecurity.investigation.active.all}
     * @param override  whether the viewer holds {@code homelandsecurity.investigation.override}
     * @param reader    whether the viewer may read a case they cannot claim: they pass the case board's
     *                  gate ({@link CaseBoardMenu#mayOpen}), or the gate of the staff screen they open
     *                  it from
     */
    public record Viewer(boolean detective, boolean activeAll, boolean override, boolean reader) {

        /** The permissions a player holds now, reading cases by the case board's gate. */
        public static @NotNull Viewer of(@NotNull Permissible viewer) {
            return new Viewer(HomelandSecurityPermission.DETECTIVE.has(viewer),
                    HomelandSecurityPermission.INVESTIGATION_ACTIVE_ALL.has(viewer),
                    HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(viewer),
                    CaseBoardMenu.mayOpen(viewer));
        }

        /** This viewer, who may also read a case they cannot claim when {@code staffGate} lets them. */
        public @NotNull Viewer readingToo(boolean staffGate) {
            return new Viewer(detective, activeAll, override, reader || staffGate);
        }
    }

    private CaseBoardRows() {
    }

    /** Whether a row in {@code section} opens anything for {@code viewer}: the board's open rule. */
    public static boolean opens(@NotNull Permissible viewer, @NotNull CaseSection section) {
        return mayOpen(Viewer.of(viewer), section) != Opening.NONE;
    }

    /**
     * What a row in {@code section} opens for {@code viewer}. An unclaimed case asks a detective
     * whether to claim it, and opens read-only for a {@link Viewer#reader reader} who could not claim
     * it, and for nobody else. Another
     * detective's case opens read-only for anyone who may see that list, and can be changed only
     * with override.
     */
    public static @NotNull Opening mayOpen(@NotNull Viewer viewer, @NotNull CaseSection section) {
        return switch (section) {
            case UNCLAIMED -> {
                if (viewer.detective()) {
                    yield Opening.CLAIM;
                }
                yield viewer.reader() ? Opening.READ_ONLY : Opening.NONE;
            }
            case YOURS, CLOSED -> Opening.CHANGE;
            case OTHERS -> {
                if (viewer.override()) {
                    yield Opening.CHANGE;
                }
                yield viewer.activeAll() ? Opening.READ_ONLY : Opening.NONE;
            }
        };
    }
}
