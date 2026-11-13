package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * One button on Admin Tools, in the order the screen lists them. Each needs every permission its
 * own command checks.
 */
public enum AdminTool {

    /** {@code /hs admin scanner add} and {@code remove}. */
    SCANNERS(HomelandSecurityPermission.ADMIN_TOOLS, HomelandSecurityPermission.ADMIN_SCANNER_MANAGE),

    /** {@code /hs admin minigame list}. */
    MINIGAMES(HomelandSecurityPermission.ADMIN_TOOLS),

    /** {@code /hs admin shots}. */
    SHOTS(HomelandSecurityPermission.ADMIN_TOOLS),

    /** {@code /hs reload}. */
    RELOAD(HomelandSecurityPermission.CORE_RELOAD);

    private final @NotNull List<HomelandSecurityPermission> permissions;

    AdminTool(@NotNull HomelandSecurityPermission... permissions) {
        this.permissions = List.of(permissions);
    }

    /** Whether a viewer holding the nodes {@code hasPermission} accepts may use this tool. */
    public boolean permitted(@NotNull Predicate<String> hasPermission) {
        return permissions.stream().allMatch(permission -> hasPermission.test(permission.getPermission()));
    }

    /**
     * @param hasPermission whether the viewer holds a permission node
     * @return the tools the viewer may use, in the order the screen lists them
     */
    public static @NotNull List<AdminTool> allowed(@NotNull Predicate<String> hasPermission) {
        return Arrays.stream(values()).filter(tool -> tool.permitted(hasPermission)).toList();
    }
}
