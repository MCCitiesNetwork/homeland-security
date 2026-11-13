package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which staff actions the player file offers a viewer. Each needs the permission its command
 * checks, and is left out where it would do nothing for this player.
 */
public final class PlayerFileActions {

    /** A staff action, in the order the file lists them. */
    public enum Action {
        /** {@code /wanted create}: needs {@code wanted.create}. */
        FILE_CHARGES,
        /** {@code /hs admin jail}: needs {@code admin.tools} and {@code admin.jail}. */
        SEND_TO_JAIL,
        /** The wanted history screen's Track: needs {@code officer}. */
        TRACK,
        /** {@code /hs admin wanted clear}: needs {@code admin.tools}. */
        CLEAR_WANTED_POINTS,
        /** {@code /hs admin debt forgive}: needs {@code admin.tools}. */
        FORGIVE_ALL,
        /** {@code /hs admin sentence}: needs {@code admin.tools} and {@code admin.jail}. */
        ADJUST_SENTENCE,
        /** {@code /hs admin release}: needs {@code admin.tools} and {@code admin.jail}. */
        RELEASE
    }

    /**
     * What the file knows about the player that decides whether an action applies.
     *
     * @param self     the viewer is looking at their own file
     * @param online   the player is online
     * @param serving  the player has a sentence with time left
     * @param fugitive the player is an online fugitive
     * @param wanted   the player's wanted level is above zero
     * @param owes     the player owes unpaid fines
     */
    public record Target(boolean self, boolean online, boolean serving, boolean fugitive,
                         boolean wanted, boolean owes) {
    }

    private PlayerFileActions() {
    }

    /**
     * @param hasPermission whether the viewer holds a permission node
     * @param target        the player the file is about
     * @return the actions to show, in order
     */
    public static @NotNull List<Action> shown(@NotNull Predicate<String> hasPermission, @NotNull Target target) {
        List<Action> shown = new ArrayList<>();
        for (Action action : Action.values()) {
            if (permitted(action, hasPermission) && applies(action, target)) {
                shown.add(action);
            }
        }
        return List.copyOf(shown);
    }

    /** Whether the viewer holds what the action's command needs. */
    public static boolean permitted(@NotNull Action action, @NotNull Predicate<String> hasPermission) {
        return switch (action) {
            case FILE_CHARGES -> has(hasPermission, HomelandSecurityPermission.WANTED_CREATE);
            case TRACK -> has(hasPermission, HomelandSecurityPermission.OFFICER);
            case CLEAR_WANTED_POINTS, FORGIVE_ALL -> has(hasPermission, HomelandSecurityPermission.ADMIN_TOOLS);
            case SEND_TO_JAIL, ADJUST_SENTENCE, RELEASE -> has(hasPermission, HomelandSecurityPermission.ADMIN_TOOLS)
                    && has(hasPermission, HomelandSecurityPermission.ADMIN_JAIL);
        };
    }

    /**
     * Whether the action would do something for this player. The same checks its command makes
     * before it acts.
     */
    public static boolean applies(@NotNull Action action, @NotNull Target target) {
        return switch (action) {
            case FILE_CHARGES -> true;
            // The jail list needs the player here, and a sentence already running is changed, not
            // started again. A fugitive is the exception: jailing them is the recapture.
            case SEND_TO_JAIL -> target.online() && (!target.serving() || target.fugitive());
            case TRACK -> target.online() && !target.self();
            case CLEAR_WANTED_POINTS -> target.wanted();
            case FORGIVE_ALL -> target.owes();
            case ADJUST_SENTENCE, RELEASE -> target.serving();
        };
    }

    private static boolean has(@NotNull Predicate<String> hasPermission, @NotNull HomelandSecurityPermission permission) {
        return hasPermission.test(permission.getPermission());
    }
}
