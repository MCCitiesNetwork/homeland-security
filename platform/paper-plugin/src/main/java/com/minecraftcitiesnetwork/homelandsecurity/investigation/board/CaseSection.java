package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The four kinds of case a detective might be looking for, in the order they matter to someone
 * deciding what to do next.
 * <p>
 * Each one is its own screen behind its own button. Keeping who may see a section on the section
 * itself means the hub and the list cannot disagree about it: the hub offers a button exactly when
 * the list would have rows to show. What a row opens is {@link CaseBoardRows}'s to say.
 *
 * <h2>Two different things a permission can do</h2>
 * A permission either lets a section exist at all, or widens what it contains. Closed cases have
 * both a personal half and a wider one - your own history is yours without asking, and everyone
 * else's needs a node - so treating one permission as both hid the section from the very people it
 * was meant to serve: their own closed cases were gathered and then left unreachable, because the
 * button was gated on the node that only widens the list.
 */
public enum CaseSection {

    /** Reported, nobody assigned. Clicking one asks whether to claim it. */
    UNCLAIMED(Gate.open()),

    /** Open, and you are a detective on it. Clicking one opens the case. */
    YOURS(Gate.open()),

    /**
     * Open, held by someone else. Gated outright, because there is no personal half of it: every
     * case here is somebody else's. Clicking one opens it to read.
     */
    OTHERS(Gate.requiring(HomelandSecurityPermission.INVESTIGATION_ACTIVE_ALL)),

    /**
     * Solved or cold. Always available, because a case you worked is your own history and it used
     * to vanish from every list the moment it closed. The node widens it to everyone else's.
     */
    CLOSED(Gate.widenedBy(HomelandSecurityPermission.INVESTIGATION_CLOSED_ALL));

    /** What a section needs, and what widens it: either, both or neither. */
    private static final class Gate {

        private @Nullable HomelandSecurityPermission required;
        private @Nullable HomelandSecurityPermission widens;

        /** No node needed, and none that widens. */
        static @NotNull Gate open() {
            return new Gate();
        }

        /** Gated outright by {@code required}. */
        static @NotNull Gate requiring(@NotNull HomelandSecurityPermission required) {
            Gate gate = new Gate();
            gate.required = required;
            return gate;
        }

        /** Always there, and wider for a viewer holding {@code widens}. */
        static @NotNull Gate widenedBy(@NotNull HomelandSecurityPermission widens) {
            Gate gate = new Gate();
            gate.widens = widens;
            return gate;
        }
    }

    private final @Nullable HomelandSecurityPermission required;
    private final @Nullable HomelandSecurityPermission widens;

    CaseSection(@NotNull Gate gate) {
        this.required = gate.required;
        this.widens = gate.widens;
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
