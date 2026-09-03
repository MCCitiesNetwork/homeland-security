package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The four kinds of case a detective might be looking for, in the order they matter to someone
 * deciding what to do next.
 * <p>
 * Each one is its own screen behind its own button. Keeping what a section is - who may see it, and
 * whether its rows lead anywhere - on the section itself means the hub and the list cannot disagree
 * about it: the hub offers a button exactly when the list would have rows to show.
 *
 * <h2>Two different things a permission can do</h2>
 * A permission either lets a section exist at all, or widens what it contains. Closed cases have
 * both a personal half and a wider one - your own history is yours without asking, and everyone
 * else's needs a node - so treating one permission as both hid the section from the very people it
 * was meant to serve: their own closed cases were gathered and then left unreachable, because the
 * button was gated on the node that only widens the list.
 */
public enum CaseSection {

    /** Reported, nobody assigned. Clicking one opens the report so it can be taken. */
    UNCLAIMED(null, null, true),

    /** Open, and you are a detective on it. Clicking one opens the case. */
    YOURS(null, null, true),

    /**
     * Open, held by someone else. Gated outright, because there is no personal half of it: every
     * case here is somebody else's. Read-only by design - the permission says a case is being
     * worked and by whom, not what is in it.
     */
    OTHERS(HomelandSecurityPermission.INVESTIGATION_ACTIVE_ALL, null, false),

    /**
     * Solved or cold. Always available, because a case you worked is your own history and it used
     * to vanish from every list the moment it closed. The node widens it to everyone else's.
     */
    CLOSED(null, HomelandSecurityPermission.INVESTIGATION_CLOSED_ALL, true);

    private final @Nullable HomelandSecurityPermission required;
    private final @Nullable HomelandSecurityPermission widens;
    private final boolean rowsOpen;

    CaseSection(
            @Nullable HomelandSecurityPermission required,
            @Nullable HomelandSecurityPermission widens,
            boolean rowsOpen) {
        this.required = required;
        this.widens = widens;
        this.rowsOpen = rowsOpen;
    }

    /**
     * Whether this section's rows lead anywhere. A row that opens nothing is a body line rather
     * than a button, so a screen never offers a click it will refuse.
     */
    public boolean rowsOpen() {
        return rowsOpen;
    }

    /**
     * Whether the section exists for this viewer at all. A section that does exist may still be
     * empty, which the hub treats the same way - no button either way.
     */
    public boolean visibleTo(@NotNull CommandSender viewer) {
        return required == null || holds(viewer, required);
    }

    /**
     * Whether this viewer sees the whole of the section rather than only their own part of it.
     * Meaningless for a section with no wider half, which answers false.
     */
    public boolean widenedFor(@NotNull CommandSender viewer) {
        return widens != null && holds(viewer, widens);
    }

    /**
     * {@link HomelandSecurityPermission#INVESTIGATION_OVERRIDE} satisfies any of these, since it
     * already means seeing every case.
     */
    private static boolean holds(@NotNull CommandSender viewer, @NotNull HomelandSecurityPermission permission) {
        return permission.has(viewer) || HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(viewer);
    }
}
